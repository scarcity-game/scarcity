package com.pessimisticit.scarcity.controller;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import java.util.Map;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * What every controller service sets (prefix {@code controller}, the same block as
 * {@link EndpointProperties}): who it is, how it draws its choices and how it passes a turn it can't play.
 *
 * @param principal    the service principal; also the prefix of its metrics ({@code <principal>.intents}),
 *                     observations and threads
 * @param seed         the draws' seed; null: random, logged at startup
 * @param weights      choice name to weight; a choice with weight 0 is never made
 * @param fallbackWait game seconds of the {@code wait} answered when no choice yields an intent, so
 *                     the turn passes on; null: {@value #DEFAULT_FALLBACK_WAIT}
 */
@Validated
@ConfigurationProperties("controller")
public record CommonProperties(
        @NotNull @Pattern(regexp = "[a-z][a-z0-9-]*") String principal,
        Long seed,
        @NotEmpty Map<String, @NotNull @PositiveOrZero Double> weights,
        @Positive Double fallbackWait) {

    static final double DEFAULT_FALLBACK_WAIT = 1.0;

    public CommonProperties {
        weights = weights == null ? null : Map.copyOf(weights);
        fallbackWait = fallbackWait == null ? DEFAULT_FALLBACK_WAIT : fallbackWait;
    }

    /** Whether {@code choice} may be made at all: its weight is above 0. */
    public boolean allows(String choice) {
        return weights.getOrDefault(choice, 0.0) > 0.0;
    }
}
