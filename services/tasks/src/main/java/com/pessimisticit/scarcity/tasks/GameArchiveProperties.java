package com.pessimisticit.scarcity.tasks;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotNull;
import java.time.Duration;
import org.hibernate.validator.constraints.time.DurationMin;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * {@code tasks.archive}: when the archiver archives closed games and deletes their areas (docs/resources.md, "Game
 * status"; #505).
 *
 * @param grace a closed game that people played (a user controls an entity in it) is archived this long after
 *        it closed
 * @param unplayedGrace and one only services played (a dive, an orbiter), this long; no more than {@code grace}
 * @param budget how long one run spends deleting areas; the rest waits for the next run. Less than the CronJob's
 *        {@code activeDeadlineSeconds}
 */
@Validated
@ConfigurationProperties("tasks.archive")
record GameArchiveProperties(
        @NotNull @DurationMin(millis = 0) Duration grace,
        @NotNull @DurationMin(millis = 0) Duration unplayedGrace,
        @NotNull @DurationMin(millis = 1) Duration budget) {

    @AssertTrue(message = "unplayed-grace must be no longer than grace")
    boolean isUnplayedGraceShorter() {
        return grace == null || unplayedGrace == null || unplayedGrace.compareTo(grace) <= 0;
    }
}
