package com.pessimisticit.scarcity.subscriptions;

import java.time.Instant;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.TaskScheduler;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;

/**
 * Who a socket is, and for how long (docs/websocket.md): it must send its auth frame within the auth timeout, and
 * is closed when its token expires.
 */
@Component
class SocketAuth {

    private static final Logger LOG = LoggerFactory.getLogger(SocketAuth.class);

    private final JwtDecoder jwtDecoder;
    private final TaskScheduler scheduler;
    private final SubscriptionsProperties subscriptionsProperties;

    SocketAuth(JwtDecoder jwtDecoder, TaskScheduler scheduler, SubscriptionsProperties subscriptionsProperties) {
        this.jwtDecoder = jwtDecoder;
        this.scheduler = scheduler;
        this.subscriptionsProperties = subscriptionsProperties;
    }

    /** Closes {@code client} if it hasn't authenticated when the auth timeout is up. */
    void expect(Client client) {
        client.awaitAuth(scheduler.schedule(() -> {
            if (!client.isAuthed()) {
                client.close(Client.CLOSE_UNAUTHORIZED, "auth timeout");
            }
        }, Instant.now().plus(subscriptionsProperties.authTimeout())));
    }

    /** Logs {@code client} in with the auth frame's token; if that is no good, closes it and returns empty. */
    Optional<Client.Login> authenticate(Client client, JsonNode frame) {
        JsonNode token = frame.get("token");
        if (token == null || !token.isTextual() || token.asText().isEmpty()) {
            return refuse(client);
        }
        Jwt jwt;
        try {
            jwt = jwtDecoder.decode(token.asText());
        } catch (JwtException | IllegalArgumentException e) {
            LOG.debug("rejected token for {}: {}", client.id(), e.toString());
            return refuse(client);
        }
        Instant exp = jwt.getExpiresAt();
        // The decoder tolerates 60 s of clock skew; this service doesn't.
        if (exp == null || !exp.isAfter(Instant.now()) || jwt.getSubject() == null) {
            return refuse(client);
        }
        Client.Login login = new Client.Login(jwt.getSubject(), jwt.getClaimAsString("username"),
                "service".equals(jwt.getClaimAsString("kind")), token.asText());
        client.logIn(login);
        client.awaitExpiry(scheduler.schedule(() -> client.close(Client.CLOSE_UNAUTHORIZED, "token expired"), exp));
        return Optional.of(login);
    }

    private static Optional<Client.Login> refuse(Client client) {
        client.close(Client.CLOSE_UNAUTHORIZED, "invalid token");
        return Optional.empty();
    }
}
