package com.pessimisticit.scarcity.world.play;

import com.pessimisticit.scarcity.world.SecurityConfig;
import com.pessimisticit.scarcity.world.model.Controller;
import com.pessimisticit.scarcity.world.model.Owner;
import java.util.Optional;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

/**
 * Who is calling, as the controller an entity must name to take their intent
 * (docs/actions.md, "Controllers"): a JWT with {@code kind=service} is the
 * service principal its {@code sub} names; any other is the user its
 * {@code sub} names. {@link SecurityConfig} rejects every other {@code kind}
 * before this. Anything but a JWT can't reach an endpoint, and is an error
 * rather than a guess.
 */
public final class Callers {

    /** auth's claim telling a service principal's token from a user's (absent or {@code user}). */
    public static final String KIND = "kind";
    public static final String SERVICE = "service";
    public static final String USER = "user";

    private Callers() {
    }

    /** auth's claim with a user's name; absent on a service principal's token. */
    static final String USERNAME = "username";

    /**
     * The user calling, as a game's {@link Owner}: their {@code sub} and {@code username}; empty for a service
     * principal or a user token without a username.
     */
    public static Optional<Owner> owner(Authentication auth) {
        if (!(of(auth) instanceof Controller.User user)) {
            return Optional.empty();
        }
        String username = ((JwtAuthenticationToken) auth).getToken().getClaimAsString(USERNAME);
        return username == null || username.isBlank() ? Optional.empty()
                : Optional.of(new Owner(user.sub(), username));
    }

    public static Controller of(Authentication auth) {
        if (auth instanceof JwtAuthenticationToken jwt) {
            String sub = jwt.getToken().getSubject();
            return SERVICE.equals(jwt.getToken().getClaimAsString(KIND))
                    ? new Controller.Service(sub)
                    : new Controller.User(sub);
        }
        throw new IllegalStateException("unexpected authentication " + auth.getClass().getName());
    }
}
