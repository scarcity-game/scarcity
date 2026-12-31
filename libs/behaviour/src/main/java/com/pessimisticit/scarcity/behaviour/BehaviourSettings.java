package com.pessimisticit.scarcity.behaviour;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.Name;
import org.springframework.validation.annotation.Validated;

/**
 * The numbers of a service's behaviours ({@code application.yml}, prefix {@code behaviours}), each under the name it
 * has in {@link Behaviours}. A service sets those of the behaviours its {@link Intelligence} has. Times are game
 * seconds, distances metres.
 */
@Validated
@ConfigurationProperties("behaviours")
public record BehaviourSettings(
        @NotNull @Valid @Name("step") StepSettings stepSettings,
        @Valid @Name("contemplate") ContemplateSettings contemplateSettings,
        @Valid @Name("sleep") SleepSettings sleepSettings,
        @Valid @Name("yell") YellSettings yellSettings,
        @Valid @Name("flee") FleeSettings fleeSettings,
        @Valid @Name("withdraw") WithdrawSettings withdrawSettings,
        @Valid @Name("gather") GatherSettings gatherSettings,
        @Valid @Name("search") SearchSettings searchSettings,
        @Valid @Name("listen") ListenSettings listenSettings,
        @Valid @Name("attacked") AttackedSettings attackedSettings,
        @Valid @Name("drift") DriftSettings driftSettings,
        @Valid @Name("confront") ConfrontSettings confrontSettings,
        @Valid @Name("graze") GrazeSettings grazeSettings,
        @Valid @Name("pause") PauseSettings pauseSettings) {

    /** Any step, whatever for, is at most {@code maxDistance}. */
    public record StepSettings(@Positive double maxDistance) {
    }

    /** It pauses for {@code duration} on {@code share} of such turns; 0: never. */
    public record ContemplateSettings(@PositiveOrZero @DecimalMax("0.5") double share, @Positive double duration) {
    }

    /** It falls asleep after {@code quiet} in which nothing stirred it. */
    public record SleepSettings(@PositiveOrZero double quiet) {
    }

    /** It yells at a foe in sight after {@code quiet} with none. */
    public record YellSettings(@PositiveOrZero double quiet) {
    }

    /** One that fled is itself again with {@code until} of its max hp. */
    public record FleeSettings(@Positive @DecimalMax("1.0") double until) {
    }

    /** Out of sight of a foe it can't get at, it goes to look again after {@code patience}. */
    public record WithdrawSettings(@PositiveOrZero double patience) {
    }

    /** A pack gathers within {@code distance} of its quarry, for at most {@code patience}. */
    public record GatherSettings(@Positive double distance, @PositiveOrZero double patience) {
    }

    /** It looks where it last saw a foe only if that was at most {@code maxAge} ago. */
    public record SearchSettings(@PositiveOrZero double maxAge) {
    }

    /** It goes toward a noise only if it heard it at most {@code maxAge} ago. */
    public record ListenSettings(@PositiveOrZero double maxAge) {
    }

    /** It goes toward an unseen attack, or flees from it, only if that was at most {@code maxAge} ago. */
    public record AttackedSettings(@PositiveOrZero double maxAge) {
    }

    /** The spread, in radians, of the headings one that drifts takes around the straight line to its prey. */
    public record DriftSettings(@PositiveOrZero double sd) {
    }

    /** It calms down {@code patience} after it last saw whom it was confronted by. */
    public record ConfrontSettings(@Positive double patience) {
    }

    /** It takes steps of {@code distance}, and stands for {@code duration} on {@code share} of its turns instead. */
    public record GrazeSettings(@Positive double distance, @PositiveOrZero @DecimalMax("0.95") double share,
            @Positive double duration) {
    }

    /** One pause's {@code duration}. */
    public record PauseSettings(@Positive double duration) {
    }
}
