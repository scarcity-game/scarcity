package com.pessimisticit.scarcity.microbe;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.Name;
import org.springframework.validation.annotation.Validated;

/**
 * How microbe's choices plan ({@code application.yml}, prefix {@code microbe}). Who it is and
 * where the services are is {@code controller} (libs/service-controller).
 */
@Validated
@ConfigurationProperties("microbe")
public record MicrobeProperties(
        @NotNull @Valid @Name("step") StepSettings stepSettings,
        @NotNull @Valid @Name("sleep") SleepSettings sleepSettings,
        @NotNull @Valid @Name("wait") WaitSettings waitSettings) {

    /**
     * {@code step}: at most {@code distance}, on a drawn heading; {@code driftSd} is the spread, in radians, of the
     * headings a creature that drifts takes around the straight line to its prey.
     */
    public record StepSettings(@Positive double distance, @PositiveOrZero double driftSd) {
    }

    /** It falls asleep after {@code quiet} game seconds in which nothing stirred it. */
    public record SleepSettings(@PositiveOrZero double quiet) {
    }

    /** {@code wait}'s duration (game time). */
    public record WaitSettings(@Positive double duration) {
    }
}
