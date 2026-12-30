package com.pessimisticit.scarcity.brawler;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.Name;
import org.springframework.validation.annotation.Validated;

/**
 * How brawler's choices plan ({@code application.yml}, prefix {@code brawler}). Who it is and
 * where the services are is {@code controller} (libs/service-controller).
 */
@Validated
@ConfigurationProperties("brawler")
public record BrawlerProperties(
        @NotNull @Valid @Name("step") StepSettings stepSettings,
        @NotNull @Valid @Name("search") SearchSettings searchSettings,
        @NotNull @Valid @Name("alarm") AlarmSettings alarmSettings,
        @NotNull @Valid @Name("sleep") SleepSettings sleepSettings,
        @NotNull @Valid @Name("withdraw") WithdrawSettings withdrawSettings,
        @NotNull @Valid @Name("contemplate") ContemplateSettings contemplateSettings,
        @NotNull @Valid @Name("wait") WaitSettings waitSettings) {

    /** {@code step} toward the quarry: at most this far in one step. */
    public record StepSettings(@Positive double maxDistance) {
    }

    /**
     * Looking for a foe where it was last seen: only if that was at most {@code maxAge} game seconds ago. Going toward
     * a noise: only if it was heard at most {@code maxHeardAge} game seconds ago.
     */
    public record SearchSettings(@PositiveOrZero double maxAge, @PositiveOrZero double maxHeardAge) {
    }

    /** It yells at a foe in sight after {@code quiet} game seconds with none. */
    public record AlarmSettings(@PositiveOrZero double quiet) {
    }

    /** It falls asleep after {@code quiet} game seconds in which nothing stirred it. */
    public record SleepSettings(@PositiveOrZero double quiet) {
    }

    /** Out of sight of a foe it can't get at, it goes to look again after {@code patience} game seconds. */
    public record WithdrawSettings(@PositiveOrZero double patience) {
    }

    /** It pauses for {@code duration} game seconds on {@code share} of its turns in a fight or roaming; 0: never. */
    public record ContemplateSettings(@PositiveOrZero @DecimalMax("0.5") double share, @Positive double duration) {
    }

    /** {@code wait}'s duration (game time), with nobody to fight or no way to them. */
    public record WaitSettings(@Positive double duration) {
    }
}
