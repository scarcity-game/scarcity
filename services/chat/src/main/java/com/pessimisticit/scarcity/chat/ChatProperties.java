package com.pessimisticit.scarcity.chat;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.Duration;
import org.hibernate.validator.constraints.time.DurationMin;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/** {@code scarcity.chat.*}; the defaults are in application.yml. */
@Validated
@ConfigurationProperties("scarcity.chat")
public record ChatProperties(@NotBlank String jwtIssuer, @NotNull @Valid Limit limit,
        @NotNull @Valid History history, @NotNull @Valid World world) {

    /** world's resource API, which says what games there are. */
    public record World(@NotBlank String url, @NotNull @DurationMin(millis = 1) Duration connectTimeout,
            @NotNull @DurationMin(millis = 1) Duration readTimeout) {
    }

    /** Each user may post and edit {@code messages} times in {@code window}. */
    public record Limit(@Min(1) int messages, @NotNull @DurationMin(seconds = 1) Duration window) {
    }

    /** The newest {@code size} messages are served; none older than {@code retention}. */
    public record History(@Min(1) @Max(1000) int size, @NotNull @DurationMin(seconds = 1) Duration retention,
            @NotNull @DurationMin(seconds = 1) Duration cleanupInterval) {
    }
}
