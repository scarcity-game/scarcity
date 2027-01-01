package com.pessimisticit.scarcity.subscriptions;

import java.io.IOException;
import java.net.URI;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ScheduledFuture;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.PingMessage;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.ConcurrentWebSocketSessionDecorator;
import org.springframework.web.util.UriComponentsBuilder;
import tools.jackson.databind.JsonNode;

/**
 * One connected socket. All writes go through a {@link ConcurrentWebSocketSessionDecorator}
 * (one writer at a time, bounded buffer, send time limit; a client that overflows is closed).
 */
final class Client {

    private static final Logger LOG = LoggerFactory.getLogger(Client.class);

    static final int CLOSE_BAD_FRAME = 4400;
    static final int CLOSE_UNAUTHORIZED = 4401;
    /** Service restart: the pod is draining; reconnect (docs/websocket.md, "Drain"). */
    static final int CLOSE_RESTART = 1012;

    private final WebSocketSession out;
    /** The socket's area, from the connect URL's {@code area} (the hash key), or null. */
    private final String area;
    /** Areas this socket is subscribed to. */
    private final Set<String> areas;
    /**
     * For a user's socket, the game of each area it has had {@code subscribed} for: whose chat rooms it is in.
     * Guarded by this object's monitor, so that no chat frame overtakes {@code subscribed} or follows
     * {@code unsubscribed}.
     */
    private final Map<String, String> rooms;
    private volatile boolean closed;
    /** Who the socket authenticated as; null until it has. */
    private volatile Login login;
    private volatile ScheduledFuture<?> authTimer;
    private volatile ScheduledFuture<?> expiryTimer;

    Client(WebSocketSession session, String area, SubscriptionsProperties subscriptionsProperties) {
        this.area = area;
        this.areas = ConcurrentHashMap.newKeySet();
        this.rooms = new HashMap<>();
        this.out = new ConcurrentWebSocketSessionDecorator(session,
                (int) subscriptionsProperties.sendTimeLimit().toMillis(), subscriptionsProperties.sendBufferBytes());
    }

    /** An area socket subscribes to its own area only; a socket with no area to any. */
    boolean maySubscribe(String areaId) {
        return area == null || area.equals(areaId);
    }

    boolean isIn(String areaId) {
        return areas.contains(areaId);
    }

    void joined(String areaId) {
        areas.add(areaId);
    }

    /** Returns true if the socket was subscribed to {@code areaId}. */
    synchronized boolean left(String areaId) {
        rooms.remove(areaId);
        return areas.remove(areaId);
    }

    /** A copy of the areas the socket is subscribed to. */
    List<String> areas() {
        return List.copyOf(areas);
    }

    /** The timer that closes the socket if it doesn't authenticate. */
    void awaitAuth(ScheduledFuture<?> timer) {
        authTimer = timer;
    }

    void logIn(Login authenticated) {
        login = authenticated;
    }

    /**
     * Sends the area's {@code subscribed}; a user's socket is in the chat room of {@code gameId} (null: none) from then
     * on.
     */
    synchronized void subscribed(String areaId, String gameId, TextMessage subscribed) {
        send(subscribed);
        if (gameId != null && !login.service()) {
            rooms.put(areaId, gameId);
        }
    }

    /** Sends a chat frame of {@code gameId}'s room, if the socket is in it. */
    synchronized void chat(String gameId, TextMessage frame) {
        if (rooms.containsValue(gameId)) {
            send(frame);
        }
    }

    /** The timer that closes the socket when its token expires. */
    void awaitExpiry(ScheduledFuture<?> timer) {
        expiryTimer = timer;
    }

    boolean isAuthed() {
        return login != null;
    }

    /** The raw JWT, passed to world on subscribe; null until authenticated. */
    String token() {
        Login current = login;
        return current == null ? null : current.token();
    }

    /** Whether this socket's principal is {@code controller}. */
    boolean plays(JsonNode controller) {
        Login current = login;
        return current != null && current.plays(controller);
    }

    /** The connect URL's {@code area} query parameter (docs/websocket.md, "Endpoint"), or null. */
    static String socketArea(WebSocketSession session) {
        URI uri = session.getUri();
        if (uri == null) {
            return null;
        }
        String area = UriComponentsBuilder.fromUri(uri).build().getQueryParams().getFirst("area");
        return area == null || area.isEmpty() ? null : URLDecoder.decode(area, StandardCharsets.UTF_8);
    }

    String id() {
        return out.getId();
    }

    boolean isOpen() {
        return !closed && out.isOpen();
    }

    void markClosed() {
        closed = true;
    }

    void send(TextMessage message) {
        if (closed) {
            return;
        }
        try {
            out.sendMessage(message);
        } catch (IOException | RuntimeException e) {
            // Includes SessionLimitExceededException (slow client): the decorator has closed the socket.
            LOG.debug("send to {} failed: {}", id(), e.toString());
        }
    }

    void ping() {
        if (closed) {
            return;
        }
        try {
            out.sendMessage(new PingMessage());
        } catch (IOException | RuntimeException e) {
            LOG.debug("ping to {} failed: {}", id(), e.toString());
        }
    }

    void close(int code, String reason) {
        try {
            out.close(new CloseStatus(code, reason));
        } catch (IOException | RuntimeException e) {
            LOG.debug("close of {} failed: {}", id(), e.toString());
        }
    }

    void cancelTimers() {
        ScheduledFuture<?> authTimerFuture = authTimer;
        if (authTimerFuture != null) {
            authTimerFuture.cancel(false);
        }
        ScheduledFuture<?> expiryTimerFuture = expiryTimer;
        if (expiryTimerFuture != null) {
            expiryTimerFuture.cancel(false);
        }
    }

    /**
     * A verified JWT: {@code user} is its subject, a service principal's if {@code service} ({@code kind=service});
     * {@code username} is null for a token that has none.
     */
    record Login(String user, String username, boolean service, String token) {

        boolean plays(JsonNode controller) {
            return switch (ControllerKind.fromString(controller.path("kind").asText())) {
                case USER -> !service && user.equals(controller.path("sub").asText(null));
                case SERVICE -> service && user.equals(controller.path("principal").asText(null));
                default -> false;
            };
        }
    }
}
