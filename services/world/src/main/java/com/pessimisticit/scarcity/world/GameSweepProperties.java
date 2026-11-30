package com.pessimisticit.scarcity.world;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotNull;
import java.time.Duration;
import org.hibernate.validator.constraints.time.DurationMin;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * {@code world.games}: when the sweep idles and closes games nobody acts in (docs/resources.md, "Game status";
 * #503).
 *
 * @param idleAfter a game nobody acted in for this long is {@code idle}
 * @param closeAfter and for this long, {@code closed} ({@code closedBecause: idle}); more than {@code idleAfter}
 * @param every how often the sweep runs: the most a status lags behind
 */
@Validated
@ConfigurationProperties("world.games")
record GameSweepProperties(
        @NotNull @DurationMin(millis = 1) Duration idleAfter,
        @NotNull @DurationMin(millis = 1) Duration closeAfter,
        @NotNull @DurationMin(millis = 1) Duration every) {

    @AssertTrue(message = "close-after must be longer than idle-after")
    boolean isCloseAfterIdle() {
        return idleAfter == null || closeAfter == null || closeAfter.compareTo(idleAfter) > 0;
    }
}
