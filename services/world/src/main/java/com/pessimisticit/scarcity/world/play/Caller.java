package com.pessimisticit.scarcity.world.play;

import com.pessimisticit.scarcity.world.SecurityConfig;
import com.pessimisticit.scarcity.world.model.Controller;
import com.pessimisticit.scarcity.world.model.Owner;
import java.util.Optional;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

/**
 * Who is calling: {@code controller} is the one an entity must name to take their intent
 * (docs/actions.md, "Controllers"), {@code username} the name on their token, null if it has none.
 * A JWT with {@code kind=service} is the service principal its {@code sub} names; any other is the
 * user its {@code sub} names. {@link SecurityConfig} rejects every other {@code kind} before this.
 */
public record Caller(Controller controller, String username) {

    /** auth's claim telling a service principal's token from a user's (absent or {@code user}). */
    public static final String KIND = "kind";
    public static final String SERVICE = "service";
    public static final String USER = "user";

    /** auth's claim with a user's name; absent on a service principal's token. */
    static final String USERNAME = "username";

    /** Anything but a JWT can't reach an endpoint, and is an error rather than a guess. */
    public static Caller of(Authentication auth) {
        if (auth instanceof JwtAuthenticationToken jwt) {
            String sub = jwt.getToken().getSubject();
            Controller controller = SERVICE.equals(jwt.getToken().getClaimAsString(KIND))
                    ? new Controller.Service(sub)
                    : new Controller.User(sub);
            return new Caller(controller, jwt.getToken().getClaimAsString(USERNAME));
        }
        throw new IllegalStateException("unexpected authentication " + auth.getClass().getName());
    }

    /**
     * The caller as a game's {@link Owner}: their {@code sub} and {@code username}; empty for a service
     * principal or a user token without a username.
     */
    public Optional<Owner> owner() {
        if (!(controller instanceof Controller.User user) || username == null || username.isBlank()) {
            return Optional.empty();
        }
        return Optional.of(new Owner(user.sub(), username));
    }
}
