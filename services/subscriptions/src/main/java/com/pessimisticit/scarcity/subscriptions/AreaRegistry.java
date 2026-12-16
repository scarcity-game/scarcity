package com.pessimisticit.scarcity.subscriptions;

import com.pessimisticit.scarcity.observability.Spans;
import com.pessimisticit.scarcity.resourcemodel.ChangeBatch;
import com.pessimisticit.scarcity.resourcemodel.MicrometerTracing;
import io.micrometer.tracing.Tracer;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.TextMessage;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.node.ObjectNode;

/**
 * area id to sockets, plus the area's version map ({@code id -> version}, the max seen), from which the
 * version checksum is computed (docs/resources.md, "Versions"). An area is here only while a socket is
 * subscribed to it (or loading): the first subscriber LISTENs on the area's channel and then loads the map;
 * the last one to leave drops the map and UNLISTENs (#378). So a pod hears only the areas its sockets want,
 * and a pod that starts mid-game builds each map the same way the first pod did. Two pods may serve one area
 * (while pods are added or removed); each keeps its own map from the same batches, so both are right.
 *
 * <p>Locking: each {@link Area} is its own monitor, guarding its sockets, version map and the
 * pending/retired flags. Network calls to world happen outside it (under {@code Area.loadLock},
 * which also makes concurrent first subscribers share one load). Sends under the area monitor
 * only enqueue on the per-session decorator, so a slow client can't stall the area for long.
 * Ordering guarantee: a socket is added, and gets {@code subscribed} + {@code checksum}, in one
 * critical section; a batch's versions are merged and its recipients snapshotted in one
 * critical section. So a socket sees every batch applied after its checksum and none before it.
 *
 * <p>Turns (docs/websocket.md, "turn"): the area's {@code activeEntity} is kept from the load and from
 * the area's updates ({@code set.activeEntity}, or {@code unset}). A {@code reload}, or a stub of the
 * area, reads the area again from world, with a subscriber's token, on the LISTEN thread (both are
 * rare: a crossing, an area too big to send). It goes as a {@code turn} frame to the sockets whose
 * principal is its controller, and to no other: after {@code subscribed} + {@code checksum}, after
 * every {@code changes} or {@code reload} frame of the area, and with every periodic checksum.
 */
@Component
public class AreaRegistry {

    private static final Logger LOG = LoggerFactory.getLogger(AreaRegistry.class);

    private final ConcurrentHashMap<String, Area> areas;
    private final WorldClient worldClient;
    private final AreaListens areaListens;
    private final ObjectMapper json;
    private final Tracer tracer;
    private final Spans spans;

    AreaRegistry(WorldClient worldClient, AreaListens areaListens, ObjectMapper json, Tracer tracer, Spans spans) {
        this.areas = new ConcurrentHashMap<>();
        this.worldClient = worldClient;
        this.areaListens = areaListens;
        this.json = json;
        this.tracer = tracer;
        this.spans = spans;
    }

    /**
     * Subscribes {@code client} (idempotent). The first subscriber loads the version map from world with
     * {@code client}'s token. Sends {@code subscribed} then {@code checksum}. Throws
     * {@link WorldClient.WorldException} (or a RestClient exception) if the load fails; nothing
     * is subscribed then.
     */
    void subscribe(Client client, String areaId) {
        Area area;
        while (true) {
            area = areas.computeIfAbsent(areaId, Area::new);
            synchronized (area) {
                if (area.retired) {
                    continue;
                }
                if (area.clients.contains(client)) {
                    client.send(subscribed(areaId));
                    client.send(area.checksum(json));
                    area.turnFrames(json, client).forEach(client::send);
                    return;
                }
                area.pending++;
                break;
            }
        }
        try {
            ensureLoaded(area, client.token);
        } catch (RuntimeException e) {
            synchronized (area) {
                area.pending--;
                retireIfIdle(area);
            }
            throw e;
        }
        synchronized (area) {
            area.pending--;
            area.clients.add(client);
            client.areas.add(areaId);
            if (!client.isOpen()) {
                // Closed while loading; its cleanup may already have run.
                area.clients.remove(client);
                client.areas.remove(areaId);
                retireIfIdle(area);
                return;
            }
            client.send(subscribed(areaId));
            client.send(area.checksum(json));
            area.turnFrames(json, client).forEach(client::send);
        }
    }

    /** Returns true if {@code client} was subscribed. */
    boolean unsubscribe(Client client, String areaId) {
        Area area = areas.get(areaId);
        boolean was = client.areas.remove(areaId);
        if (area != null) {
            synchronized (area) {
                was |= area.clients.remove(client);
                retireIfIdle(area);
            }
        }
        return was;
    }

    /** Drops {@code client} from every area (disconnect). */
    void remove(Client client) {
        for (String areaId : new ArrayList<>(client.areas)) {
            unsubscribe(client, areaId);
        }
    }

    /** Caller holds the area's monitor. The last socket gone: drop the version map and stop the area's batches. */
    private void retireIfIdle(Area area) {
        if (area.clients.isEmpty() && area.pending == 0) {
            area.retired = true;
            areas.remove(area.id, area);
            areaListens.release(area);
        }
    }

    private void ensureLoaded(Area area, String token) {
        synchronized (area.loadLock) {
            synchronized (area) {
                if (area.loaded) {
                    return;
                }
            }
            // Before the load, so a batch committed while loading is received and merged (keeping the max).
            areaListens.listen(area);
            WorldClient.Loaded fetched =
                    spans.in("subscriptions.load-area", Map.of("area", area.id), () -> worldClient.fetch(area.id, token));
            synchronized (area) {
                // Batches that arrived while loading are already in the map: keep the max.
                fetched.versions().forEach((id, version) -> area.versions.merge(id, version, Math::max));
                area.setActiveEntity(fetched.activeEntity(), fetched.areaVersion());
                area.mergeLogSeq(fetched.logSeq());
                area.loaded = true;
            }
        }
    }

    void onBatch(ChangeBatch batch) {
        if (batch.area() == null || (batch.changes().isEmpty() && !batch.reloading())
                || batch.changes().stream().anyMatch(change -> change == null || !change.json().hasNonNull("id")
                        || !change.json().hasNonNull("resourceKind"))) {
            LOG.warn("invalid batch ignored (area={})", batch.area());
            return;
        }
        Area area = areas.get(batch.area());
        if (area == null) {
            return;
        }
        try {
            MicrometerTracing.inChildSpan(tracer, batch, "subscriptions.fanout", () -> {
                fanOut(area, batch);
                return null;
            });
        } catch (Exception e) {
            LOG.warn("fan-out of a batch for {} failed", batch.area(), e);
        }
    }

    private void fanOut(Area area, ChangeBatch batch) {
        List<Client> targets;
        boolean stale;
        synchronized (area) {
            if (area.retired) {
                return;
            }
            stale = batch.reloading() || area.missed(batch) | area.merge(batch);
            area.mergeLogSeq(batch.logSeq());
            targets = new ArrayList<>(area.clients);
        }
        if (targets.isEmpty()) {
            return;
        }
        if (stale) {
            reread(area, targets.getFirst().token);
        }
        ObjectNode frame = json.createObjectNode();
        if (batch.reloading()) {
            frame.put("type", "reload");
            frame.put("area", batch.area());
            if (batch.logSeq() != null) {
                frame.put("logSeq", batch.logSeq().longValue());
            }
            if (batch.traceparent() != null) {
                frame.put("traceparent", batch.traceparent());
            }
        } else {
            frame.put("type", "changes");
            frame.setAll((ObjectNode) json.valueToTree(batch));
        }
        TextMessage message = new TextMessage(frame.toString());
        for (Client target : targets) {
            target.send(message);
        }
        sendTurns(area, targets);
    }

    /**
     * Reads the area's versions and {@code activeEntity} again (a reload, a stub of the area, or a batch this
     * service missed, by the logSeq chain) with
     * {@code token}, a subscriber's. On failure the map stays as it was; the next checksum shows clients
     * what is off.
     */
    private void reread(Area area, String token) {
        try {
            WorldClient.Loaded fetched = worldClient.fetch(area.id, token);
            synchronized (area) {
                area.versions.clear();
                area.versions.putAll(fetched.versions());
                area.setActiveEntity(fetched.activeEntity(), fetched.areaVersion());
                area.mergeLogSeq(fetched.logSeq());
            }
        } catch (RuntimeException e) {
            LOG.warn("could not read {} again after a reload or a stub: {}", area.id, e.toString());
        }
    }

    /** Sends each of {@code targets} its turn frame, if it controls the active entity. */
    private void sendTurns(Area area, List<Client> targets) {
        for (Client target : targets) {
            List<TextMessage> frames;
            synchronized (area) {
                frames = area.turnFrames(json, target);
            }
            frames.forEach(target::send);
        }
    }

    /** Sends each socket one checksum per subscribed area from the in-memory maps. */
    void sendChecksums() {
        for (Area area : areas.values()) {
            List<Client> targets;
            TextMessage message;
            synchronized (area) {
                if (area.retired || area.clients.isEmpty() || !area.loaded) {
                    continue;
                }
                targets = new ArrayList<>(area.clients);
                message = area.checksum(json);
            }
            for (Client t : targets) {
                t.send(message);
            }
            sendTurns(area, targets);
        }
    }

    private TextMessage subscribed(String areaId) {
        ObjectNode frame = json.createObjectNode();
        frame.put("type", "subscribed");
        frame.put("area", areaId);
        return new TextMessage(frame.toString());
    }

    // Visible for tests.
    boolean hasArea(String id) {
        return areas.containsKey(id);
    }
}
