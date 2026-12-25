package com.pessimisticit.scarcity.predator;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.Name;
import org.springframework.validation.annotation.Validated;

/** How the predator plans ({@code application.yml}, prefix {@code predator}). */
@Validated
@ConfigurationProperties("predator")
public record PredatorProperties(
        @NotNull @Valid @Name("step") StepSettings stepSettings,
        @NotNull @Valid @Name("search") SearchSettings searchSettings,
        @NotNull @Valid @Name("alarm") AlarmSettings alarmSettings,
        @NotNull @Valid @Name("sleep") SleepSettings sleepSettings,
        @NotNull @Valid @Name("pack") PackSettings packSettings,
        @NotNull @Valid @Name("flee") FleeSettings fleeSettings,
        @NotNull @Valid @Name("wait") WaitSettings waitSettings) {

    /** At most {@code maxDistance} metres in one step. */
    public record StepSettings(@Positive double maxDistance) {
    }

    /**
     * It looks where it last saw a foe only if that was at most {@code maxAge} game seconds ago, and goes toward a noise
     * only if it heard it at most {@code maxHeardAge} game seconds ago.
     */
    public record SearchSettings(@PositiveOrZero double maxAge, @PositiveOrZero double maxHeardAge) {
    }

    /** It yells at a foe in sight after {@code quiet} game seconds with none. */
    public record AlarmSettings(@PositiveOrZero double quiet) {
    }

    /** It falls asleep after {@code quiet} game seconds in which nothing stirred it. */
    public record SleepSettings(@PositiveOrZero double quiet) {
    }

    /** A pack gathers within {@code distance} metres of its quarry, for at most {@code patience} game seconds. */
    public record PackSettings(@Positive double distance, @PositiveOrZero double patience) {
    }

    /** One that fled hunts again with {@code until} of its max hp. */
    public record FleeSettings(@Positive @DecimalMax("1.0") double until) {
    }

    /** {@code wait}'s duration (game time). */
    public record WaitSettings(@Positive double duration) {
    }
}
