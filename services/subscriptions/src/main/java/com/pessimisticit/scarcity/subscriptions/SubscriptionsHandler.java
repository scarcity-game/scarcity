package com.pessimisticit.scarcity.subscriptions;

import com.pessimisticit.scarcity.world.model.Ids;
import com.pessimisticit.scarcity.world.model.ResourceKind;
import java.time.Instant;
import java.util.Collection;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.TaskScheduler;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtException;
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
 * The WebSocket protocol (root AGENTS.md, "WebSocket protocol"). Frames of one session arrive
 * sequentially on one container thread, so per-client state needs no locking beyond volatiles.
 */
@Component
public class SubscriptionsHandler extends TextWebSocketHandler {

    private static final Logger LOG = LoggerFactory.getLogger(SubscriptionsHandler.class);

    private final Map<String, Client> clients;
    private final SubscriptionsProperties subscriptionsProperties;
    private final JwtDecoder jwtDecoder;
    private final AreaRegistry areaRegistry;
    private final TurnFeed turnFeed;
    private final TaskScheduler scheduler;
    private final ObjectMapper json;

    SubscriptionsHandler(SubscriptionsProperties subscriptionsProperties, JwtDecoder jwtDecoder, AreaRegistry areaRegistry,
            TurnFeed turnFeed, TaskScheduler scheduler, ObjectMapper json) {
        this.clients = new ConcurrentHashMap<>();
        this.subscriptionsProperties = subscriptionsProperties;
        this.jwtDecoder = jwtDecoder;
        this.areaRegistry = areaRegistry;
        this.turnFeed = turnFeed;
        this.scheduler = scheduler;
        this.json = json;
    }

    Collection<Client> clients() {
        return clients.values();
    }

    @Override
    public void afterConnectionEstablished(WebSocketSession session) {
        Client client = new Client(session, Client.socketArea(session), subscriptionsProperties);
        clients.put(session.getId(), client);
        client.authTimer = scheduler.schedule(() -> {
            if (!client.authed) {
                client.close(Client.CLOSE_UNAUTHORIZED, "auth timeout");
            }
        }, Instant.now().plus(subscriptionsProperties.authTimeout()));
    }

    @Override
    protected void handleTextMessage(WebSocketSession session, TextMessage message) {
        Client client = clients.get(session.getId());
        if (client == null) {
            return;
        }
        JsonNode frame = parse(message.getPayload());
        String type = frame != null && frame.path("type").isTextual() ? frame.get("type").asText() : null;
        if (!client.authed) {
            if (!"auth".equals(type)) {
                client.close(Client.CLOSE_BAD_FRAME, "auth frame required");
                return;
            }
            authenticate(client, frame);
            return;
        }
        if (frame == null) {
            error(client, "malformed frame");
            return;
        }
        try {
            FrameType ft = type == null ? null : FrameType.of(type);
            switch (ft) {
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

    private void authenticate(Client client, JsonNode frame) {
        JsonNode token = frame.get("token");
        if (token == null || !token.isTextual() || token.asText().isEmpty()) {
            client.close(Client.CLOSE_UNAUTHORIZED, "invalid token");
            return;
        }
        Jwt jwt;
        try {
            jwt = jwtDecoder.decode(token.asText());
        } catch (JwtException | IllegalArgumentException e) {
            LOG.debug("rejected token for {}: {}", client.id(), e.toString());
            client.close(Client.CLOSE_UNAUTHORIZED, "invalid token");
            return;
        }
        Instant exp = jwt.getExpiresAt();
        // The decoder tolerates 60 s of clock skew; this service doesn't.
        if (exp == null || !exp.isAfter(Instant.now()) || jwt.getSubject() == null) {
            client.close(Client.CLOSE_UNAUTHORIZED, "invalid token");
            return;
        }
        client.user = jwt.getSubject();
        client.username = jwt.getClaimAsString("username");
        client.service = "service".equals(jwt.getClaimAsString("kind"));
        client.token = token.asText();
        client.authed = true;
        client.expiryTimer = scheduler.schedule(() -> client.close(Client.CLOSE_UNAUTHORIZED, "token expired"), exp);
        ObjectNode ready = json.createObjectNode();
        ready.put("type", "ready");
        ready.put("user", client.user);
        ready.put("username", client.username);
        client.send(text(ready.toString()));
    }

    private void subscribe(Client client, JsonNode frame) {
        if (frame.path("turns").asBoolean(false)) {
            if (client.area != null) {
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
        if (client.area != null && !client.area.equals(area)) {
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
