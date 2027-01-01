package com.pessimisticit.scarcity.chat;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.Duration;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;
import org.hibernate.validator.constraints.time.DurationMin;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/** {@code scarcity.chat.*}; the defaults are in application.yml. Admins are kept lowercased. */
@Validated
@ConfigurationProperties("scarcity.chat")
public record ChatProperties(@NotNull Set<@NotBlank String> admins, @NotBlank String jwtIssuer,
        @NotNull @Valid Limit limit, @NotNull @Valid History history) {

    public ChatProperties {
        admins = admins == null ? null
                : admins.stream().map(name -> name.toLowerCase(Locale.ROOT)).collect(Collectors.toUnmodifiableSet());
    }

    /** Whether {@code username} may delete messages; auth's usernames are unique case-insensitively. */
    boolean isAdmin(String username) {
        return admins.contains(username.toLowerCase(Locale.ROOT));
    }

    /** Each user may send {@code messages} in {@code window}. */
    public record Limit(@Min(1) int messages, @NotNull @DurationMin(seconds = 1) Duration window) {
    }

    /** The newest {@code size} messages are served; none older than {@code retention}. */
    public record History(@Min(1) @Max(1000) int size, @NotNull @DurationMin(seconds = 1) Duration retention,
            @NotNull @DurationMin(seconds = 1) Duration cleanupInterval) {
    }
}
