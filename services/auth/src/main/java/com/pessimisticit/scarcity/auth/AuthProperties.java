package com.pessimisticit.scarcity.auth;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.time.Duration;
import org.hibernate.validator.constraints.time.DurationMin;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

/** Settings under {@code auth.*}, checked with Bean Validation at startup. */
@ConfigurationProperties("auth")
@Validated
public record AuthProperties(@Valid Jwt jwt, @Valid Password password, @Valid ServiceToken serviceToken,
        @Valid Unavailable unavailable, @Valid Session session) {

    public AuthProperties {
        jwt = jwt != null ? jwt : new Jwt(null, Duration.ofHours(1));
        password = password != null ? password : new Password(12);
        serviceToken = serviceToken != null ? serviceToken : new ServiceToken(null, Duration.ofMinutes(15));
        unavailable = unavailable != null ? unavailable : new Unavailable(Duration.ofSeconds(5));
        session = session != null ? session : new Session(Duration.ofDays(7), Duration.ofDays(30),
                Duration.ofMinutes(1));
    }

    /**
     * @param privateKeyPath PKCS#8 PEM RSA private key; blank means "generate an ephemeral key"
     * @param ttl token lifetime
     */
    public record Jwt(String privateKeyPath, @NotNull @DefaultValue("1h") Duration ttl) {
    }

    /**
     * Service principals exchanging an API key for a JWT ({@code POST /api/auth/service-token}).
     *
     * @param keysDir one file per principal (name = principal, content = key); blank means no keys
     * @param ttl the service token's lifetime
     */
    public record ServiceToken(String keysDir, @NotNull @DefaultValue("15m") Duration ttl) {
    }

    /**
     * How long a login lasts without the password.
     *
     * @param idle how long after it was last renewed it can be again
     * @param longest how long it can be renewed for in all
     * @param reuse how long a refresh token still works after its first use
     */
    public record Session(@NotNull @DefaultValue("7d") Duration idle, @NotNull @DefaultValue("30d") Duration longest,
            @NotNull @DefaultValue("1m") Duration reuse) {
    }

    /**
     * The 503 returned while the database cannot be reached.
     *
     * @param retryAfter sent as the {@code Retry-After} header, in whole seconds (at least 1 s)
     */
    public record Unavailable(@NotNull @DurationMin(seconds = 1) @DefaultValue("5s") Duration retryAfter) {
    }

    /** @param bcryptStrength bcrypt cost factor, 10 to 31 */
    public record Password(@Min(10) @Max(31) @DefaultValue("12") int bcryptStrength) {
    }
}
