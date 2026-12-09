package com.pessimisticit.scarcity.subscriptions;


import com.pessimisticit.scarcity.resourcemodel.TurnNotice;
import jakarta.annotation.PreDestroy;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.TextMessage;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.node.ObjectNode;

/**
 * The turn feed (docs/websocket.md, {@code "turns": true}): a socket that subscribes to it is
 * subscribed to every area whose {@code activeEntity} it controls, wherever that area is, so a
 * controller hears of turns in areas made after it connected. On subscribe it reads from world, with the
 * socket's token, the areas where someone is up in the games that can be played (a closed game gives no turns); after that it follows every area's turn notices (on their own
 * channel, so a pod hears them for areas none of its sockets is in): a notice whose controller is the
 * socket's joins it to that area, and a notice to read the area (a reload: a crossing, where a new
 * level's active entity is in no delta; or a stub of the area) reads the area from world with the
 * socket's token and joins if the socket controls its active entity. Joining is an ordinary {@link AreaRegistry}
 * subscribe ({@code subscribed}, {@code checksum}, then the {@code turn}), on one thread of its
 * own, never on the LISTEN thread. A joined area stays subscribed until the feed is unsubscribed
 * or the socket closes.
 */
@Component
public class TurnFeed {

    private static final Logger LOG = LoggerFactory.getLogger(TurnFeed.class);

    private final AreaRegistry areaRegistry;
    private final WorldClient worldClient;
    private final ObjectMapper json;
    private final Set<Client> feeds;
    private final ExecutorService joins;

    TurnFeed(AreaRegistry areaRegistry, WorldClient worldClient, ObjectMapper json) {
        this.feeds = ConcurrentHashMap.newKeySet();
        this.joins = Executors.newSingleThreadExecutor(Thread.ofPlatform().name("subscriptions-turn-feed").factory());
        this.areaRegistry = areaRegistry;
        this.worldClient = worldClient;
        this.json = json;
    }

    /** {@code client} subscribes to the feed (idempotent): {@code subscribed}, then the areas it is up in. */
    void subscribe(Client client) {
        feeds.add(client);
        client.send(frame("subscribed"));
        joins.execute(() -> joinAll(client));
    }

    /** {@code client} leaves the feed and every area it joined through it. */
    void unsubscribe(Client client) {
        feeds.remove(client);
        for (String area : List.copyOf(client.fedAreas)) {
            client.fedAreas.remove(area);
            areaRegistry.unsubscribe(client, area);
        }
        client.send(frame("unsubscribed"));
    }

    /** The socket closed; the registry drops its areas. */
    void remove(Client client) {
        feeds.remove(client);
    }

    /**
     * Called on the LISTEN thread for every area's turn notice (docs/resources.md, "Turn notices"): queues a join
     * for each feed that is up in the area, or, when the notice says to read the area, a read and a join.
     */
    void onNotice(TurnNotice notice) {
        if (feeds.isEmpty()) {
            return;
        }
        if (notice.mustRead()) {
            readAndJoin(notice.area());
            return;
        }
        JsonNode controller = notice.controller();
        if (controller == null) {
            return;
        }
        for (Client client : feeds) {
            if (!client.areas.contains(notice.area()) && TurnFrames.controls(controller, client)) {
                joins.execute(() -> join(client, notice.area()));
            }
        }
    }

    /** Queues, for each feed not in {@code area}, a read of the area and a join if it is up there. */
    private void readAndJoin(String area) {
        for (Client client : feeds) {
            if (!client.areas.contains(area)) {
                joins.execute(() -> joinIfUp(client, area));
            }
        }
    }

    /** Reads {@code area} with {@code client}'s token and joins {@code client} to it if {@code client} controls its active entity. */
    private void joinIfUp(Client client, String area) {
        if (!client.isOpen() || !feeds.contains(client) || client.areas.contains(area)) {
            return;
        }
        JsonNode up;
        try {
            up = worldClient.area(area, client.token).get("activeEntity");
        } catch (RuntimeException e) {
            LOG.warn("turn feed of {}: could not read {}: {}", client.id(), area, e.toString());
            return;
        }
        if (up != null && up.isObject() && TurnFrames.controls(up.path("controller"), client)) {
            join(client, area);
        }
    }

    private void joinAll(Client client) {
        List<JsonNode> areas;
        try {
            areas = worldClient.playableAreas(client.token);
        } catch (RuntimeException e) {
            LOG.warn("turn feed of {}: could not list the areas: {}", client.id(), e.toString());
            error(client, "could not list areas");
            return;
        }
        for (JsonNode area : areas) {
            JsonNode up = area.get("activeEntity");
            if (up != null && up.isObject() && TurnFrames.controls(up.path("controller"), client)) {
                join(client, area.path("id").asText());
            }
        }
    }

    private void join(Client client, String area) {
        if (!client.isOpen() || !feeds.contains(client) || client.areas.contains(area)) {
            return;
        }
        try {
            client.fedAreas.add(area);
            areaRegistry.subscribe(client, area);
        } catch (RuntimeException e) {
            client.fedAreas.remove(area);
            LOG.warn("turn feed of {}: could not join {}: {}", client.id(), area, e.toString());
            error(client, "could not load area " + area);
        }
    }

    private void error(Client client, String message) {
        ObjectNode out = json.createObjectNode();
        out.put("type", "error");
        out.put("message", message);
        client.send(new TextMessage(out.toString()));
    }

    private TextMessage frame(String type) {
        ObjectNode out = json.createObjectNode();
        out.put("type", type);
        out.put("turns", true);
        return new TextMessage(out.toString());
    }

    @PreDestroy
    void stop() {
        joins.shutdownNow();
    }
}
