package com.pessimisticit.scarcity.subscriptions;

import com.pessimisticit.scarcity.world.model.Ids;
import com.pessimisticit.scarcity.world.model.ResourceKind;
import java.util.Collection;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClientException;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.TextWebSocketHandler;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.node.ObjectNode;

/**
 * The WebSocket protocol (docs/websocket.md). Frames of one session arrive
 * sequentially on one container thread, so per-client state needs no locking beyond volatiles.
 */
@Component
public class SubscriptionsHandler extends TextWebSocketHandler {

    private static final Logger LOG = LoggerFactory.getLogger(SubscriptionsHandler.class);

    private final Map<String, Client> clients;
    private final SubscriptionsProperties subscriptionsProperties;
    private final SocketAuth socketAuth;
    private final AreaRegistry areaRegistry;
    private final TurnFeed turnFeed;
    private final ObjectMapper json;

    SubscriptionsHandler(SubscriptionsProperties subscriptionsProperties, SocketAuth socketAuth,
            AreaRegistry areaRegistry, TurnFeed turnFeed, ObjectMapper json) {
        this.clients = new ConcurrentHashMap<>();
        this.subscriptionsProperties = subscriptionsProperties;
        this.socketAuth = socketAuth;
        this.areaRegistry = areaRegistry;
        this.turnFeed = turnFeed;
        this.json = json;
    }

    Collection<Client> clients() {
        return clients.values();
    }

    @Override
    public void afterConnectionEstablished(WebSocketSession session) {
        Client client = new Client(session, Client.socketArea(session), subscriptionsProperties);
        clients.put(session.getId(), client);
        socketAuth.expect(client);
    }

    @Override
    protected void handleTextMessage(WebSocketSession session, TextMessage message) {
        Client client = clients.get(session.getId());
        if (client == null) {
            return;
        }
        JsonNode frame = parse(message.getPayload());
        String type = frame != null && frame.path("type").isTextual() ? frame.get("type").asText() : null;
        if (!client.isAuthed()) {
            handshake(client, type, frame);
            return;
        }
        if (frame == null) {
            error(client, "malformed frame");
            return;
        }
        dispatch(client, type, frame);
    }

    /** A socket's first frame: the auth frame, answered with {@code ready}. */
    private void handshake(Client client, String type, JsonNode frame) {
        if (!"auth".equals(type)) {
            client.close(Client.CLOSE_BAD_FRAME, "auth frame required");
            return;
        }
        socketAuth.authenticate(client, frame).ifPresent(login -> {
            ObjectNode ready = json.createObjectNode();
            ready.put("type", "ready");
            ready.put("user", login.user());
            ready.put("username", login.username());
            client.send(text(ready.toString()));
        });
    }

    /** An authenticated socket's frame. */
    private void dispatch(Client client, String type, JsonNode frame) {
        try {
            switch (FrameType.of(type)) {
                case PING -> client.send(text("{\"type\":\"pong\"}"));
                case SUBSCRIBE -> subscribe(client, frame);
                case UNSUBSCRIBE -> unsubscribe(client, frame);
                default -> error(client, "unknown type");
            }
        } catch (RuntimeException e) {
            LOG.warn("frame handling failed for {}", client.id(), e);
            error(client, "internal error");
        }
    }

    private void subscribe(Client client, JsonNode frame) {
        if (frame.path("turns").asBoolean(false)) {
            if (client.isAreaSocket()) {
                error(client, "the turn feed needs a socket with no area");
                return;
            }
            turnFeed.subscribe(client);
            return;
        }
        String area = areaOf(client, frame);
        if (area == null) {
            return;
        }
        if (!client.maySubscribe(area)) {
            error(client, "not this socket's area");
            return;
        }
        try {
            areaRegistry.subscribe(client, area);
        } catch (WorldClient.WorldException e) {
            switch (e.status()) {
                case 404 -> error(client, "unknown area");
                case 401 -> client.close(Client.CLOSE_UNAUTHORIZED, "token rejected");
                default -> error(client, "could not load area: world answered " + e.status());
            }
        } catch (RestClientException e) {
            LOG.warn("world unreachable while subscribing {} to {}: {}", client.id(), area, e.toString());
            error(client, "could not load area: world unavailable");
        }
    }

    private void unsubscribe(Client client, JsonNode frame) {
        if (frame.path("turns").asBoolean(false)) {
            turnFeed.unsubscribe(client);
            return;
        }
        String area = areaOf(client, frame);
        if (area == null) {
            return;
        }
        areaRegistry.unsubscribe(client, area);
        ObjectNode out = json.createObjectNode();
        out.put("type", "unsubscribed");
        out.put("area", area);
        client.send(text(out.toString()));
    }

    /** The frame's area id if it is a well-formed {@code area:...} id; else an error is sent and null returned. */
    private String areaOf(Client client, JsonNode frame) {
        JsonNode areaNode = frame.get("area");
        if (areaNode == null || !areaNode.isTextual() || !Ids.isValid(areaNode.asText()) || Ids.kindOf(areaNode.asText()) != ResourceKind.AREA) {
            error(client, "invalid area id");
            return null;
        }
        return areaNode.asText();
    }

    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) {
        Client client = clients.remove(session.getId());
        if (client != null) {
            client.markClosed();
            client.cancelTimers();
            turnFeed.remove(client);
            areaRegistry.remove(client);
        }
    }

    @Override
    public void handleTransportError(WebSocketSession session, Throwable exception) {
        LOG.debug("transport error on {}: {}", session.getId(), exception.toString());
    }

    private JsonNode parse(String payload) {
        try {
            JsonNode node = json.readTree(payload);
            return node != null && node.isObject() ? node : null;
        } catch (Exception e) {
            return null;
        }
    }

    private void error(Client client, String message) {
        ObjectNode out = json.createObjectNode();
        out.put("type", "error");
        out.put("message", message);
        client.send(text(out.toString()));
    }

    private static TextMessage text(String message) {
        return new TextMessage(message);
    }
}
