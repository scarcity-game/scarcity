package com.pessimisticit.scarcity.subscriptions;

import com.pessimisticit.scarcity.resourcemodel.ChangeBatch;
import com.pessimisticit.scarcity.resourcemodel.VersionChecksum;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.web.socket.TextMessage;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.node.ObjectNode;

/**
 * One area of {@link AreaRegistry}: its sockets, version map, log head and who is up. Its own monitor guards all
 * of it (the locking is described on {@link AreaRegistry}): every method but {@link #id} and {@link #loadLock}
 * is called with that monitor held.
 */
final class Area {
    private final String id;
    private final Set<Client> clients;
    private final Map<String, Long> versions;
    /** Highest ChangeBatch.logSeq seen for the area; null until one is seen. */
    private Long logSeq;
    /** The area's {@code activeEntity} (null: nobody, or not known yet), and the area version it is from. */
    private JsonNode activeEntity;
    private long upVersion;
    private final Object loadLock;
    private boolean loaded;
    /** The game the area is in; null until loaded, or if world lists none. */
    private String game;
    /** Subscribers that are loading and will join; keeps the area alive. */
    private int pending;
    private boolean retired;
    /** Whether this area holds a {@link AreaListens#listen} of its channel. */
    private boolean listened;

    Area(String id) {
        this.clients = new HashSet<>();
        this.versions = new HashMap<>();
        this.upVersion = -1;
        this.loadLock = new Object();
        this.id = id;
    }

    String id() {
        return id;
    }

    /** Held over a load, so that concurrent first subscribers share one. Taken before the area's monitor. */
    Object loadLock() {
        return loadLock;
    }

    /** Whether the area is dropped from the registry: a subscriber then starts a new one. */
    boolean retired() {
        return retired;
    }

    boolean loaded() {
        return loaded;
    }

    String game() {
        return game;
    }

    boolean has(Client client) {
        return clients.contains(client);
    }

    /** A subscriber is about to load: it must end in {@link #join} or {@link #abandon}. */
    void expect() {
        pending++;
    }

    void abandon() {
        pending--;
    }

    /** An expected subscriber becomes one of the area's sockets. */
    void join(Client client) {
        pending--;
        clients.add(client);
    }

    /** Returns true if {@code client} was one of the area's sockets. */
    boolean leave(Client client) {
        return clients.remove(client);
    }

    /** A copy of the area's sockets. */
    List<Client> clients() {
        return new ArrayList<>(clients);
    }

    /** Retires the area if no socket is in it or about to be; true if it did. */
    boolean retireIfIdle() {
        if (clients.isEmpty() && pending == 0) {
            retired = true;
            return true;
        }
        return false;
    }

    /** Records that the area's channel is to be listened on; false if it already is. */
    boolean claimListen() {
        if (listened) {
            return false;
        }
        listened = true;
        return true;
    }

    /** Gives up the claim on the area's channel; false if there was none. */
    boolean releaseListen() {
        boolean was = listened;
        listened = false;
        return was;
    }

    boolean checksumDue() {
        return !retired && !clients.isEmpty() && loaded;
    }

    /** The first load. Batches that arrived while loading are already in the map: keep the max. */
    void load(WorldClient.Loaded fetched, String gameId) {
        game = gameId;
        fetched.versions().forEach((entryId, version) -> versions.merge(entryId, version, Math::max));
        readHead(fetched);
        loaded = true;
    }

    /** A later read: world's version map replaces this one. */
    void reload(WorldClient.Loaded fetched) {
        versions.clear();
        versions.putAll(fetched.versions());
        readHead(fetched);
    }

    private void readHead(WorldClient.Loaded fetched) {
        setActiveEntity(fetched.activeEntity(), fetched.areaVersion());
        mergeLogSeq(fetched.logSeq());
    }

    /**
     * Merges a batch; true if the area must be read again: a reload, a missed batch, or a stub of the area (its
     * {@code activeEntity} is unknown). A reload carries no changes to merge.
     */
    boolean apply(ChangeBatch batch) {
        boolean stale = batch.reloading() || missed(batch) | merge(batch);
        mergeLogSeq(batch.logSeq());
        return stale;
    }

    /** Merges the batch's versions and who is the active entity; true if it has a stub of the area. */
    private boolean merge(ChangeBatch batch) {
        boolean stale = false;
        for (ChangeBatch.Change ch : batch.changes()) {
            if (ch.kind() == ChangeBatch.Change.Kind.DELETED) {
                versions.remove(ch.id());
                continue;
            }
            versions.merge(ch.id(), ch.version(), Math::max);
            if (id.equals(ch.id())) {
                stale |= mergeArea(ch);
            }
        }
        return stale;
    }

    /** Keeps the area update's {@code activeEntity}; true if it is a stub. */
    private boolean mergeArea(ChangeBatch.Change ch) {
        if (ch.kind() == ChangeBatch.Change.Kind.STUB) {
            return true;
        }
        if (ch.set().has("activeEntity")) {
            setActiveEntity(ch.set().get("activeEntity"), ch.version());
        } else if (ch.unset().contains("activeEntity")) {
            setActiveEntity(null, ch.version());
        }
        return false;
    }

    /**
     * Whether this service missed a batch of the area: the batch starts past the log head it has seen (the logSeq
     * chain; a later part of a split batch starts at the same place).
     */
    private boolean missed(ChangeBatch batch) {
        return loaded && logSeq != null && batch.fromLogSeq() != null && batch.fromLogSeq() > logSeq;
    }

    private void mergeLogSeq(Long seq) {
        if (seq != null && (logSeq == null || seq > logSeq)) {
            logSeq = seq;
        }
    }

    /**
     * Keeps {@code next} (null or not an object: nobody is active) if its area version is no older than what is kept.
     */
    private void setActiveEntity(JsonNode next, long version) {
        if (version < upVersion) {
            return;
        }
        activeEntity = next != null && next.isObject() ? next.deepCopy() : null;
        upVersion = version;
    }

    /** The {@code checksum} frame of the version map, with the log head if known. */
    TextMessage checksum(ObjectMapper json) {
        ObjectNode frame = json.createObjectNode();
        frame.put("type", "checksum");
        frame.put("area", id);
        frame.put("checksum", VersionChecksum.of(versions).hex());
        if (logSeq != null) {
            frame.put("logSeq", logSeq.longValue());
        }
        return new TextMessage(frame.toString());
    }

    /**
     * The {@code turn} frame (docs/websocket.md) {@code client} gets for the area's {@code activeEntity}: one if its
     * controller is the socket's principal, none otherwise. Pending entities get none. A user socket plays
     * {@code {"kind":"user","sub"}}; a service socket ({@code kind=service} JWT) plays
     * {@code {"kind":"service","principal"}}.
     */
    List<TextMessage> turnFrames(ObjectMapper json, Client client) {
        if (activeEntity == null || !client.plays(activeEntity.path("controller"))) {
            return List.of();
        }
        String entity = activeEntity.path("entity").asText();
        ObjectNode frame = json.createObjectNode();
        frame.put("type", "turn");
        frame.put("area", id);
        frame.put("entity", entity);
        Long version = versions.get(entity);
        if (version != null) {
            frame.put("version", version.longValue());
        }
        frame.set("since", activeEntity.path("since"));
        return List.of(new TextMessage(frame.toString()));
    }
}
