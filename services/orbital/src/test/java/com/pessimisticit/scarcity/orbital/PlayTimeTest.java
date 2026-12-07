package com.pessimisticit.scarcity.orbital;

import static org.assertj.core.api.Assertions.assertThat;

import com.pessimisticit.scarcity.controller.StubWorld;
import com.pessimisticit.scarcity.controller.TurnFrame;
import org.junit.jupiter.api.Test;

/** The orbiter is played until game time {@code orbital.max-time} (#576), and rests from then on. */
class PlayTimeTest {

    private static final double EIGHT_HOURS = 8 * 3600.0;

    private final PlayTime playTime = new PlayTime(Fixtures.properties(EIGHT_HOURS));

    private static TurnFrame at(double since) {
        return new TurnFrame(StubWorld.AREA, StubWorld.ORBITER, 1, since);
    }

    @Test
    void aTurnBeforeTheLastTimeIsPlayed() {
        assertThat(playTime.rest(at(0.0))).isEmpty();
        assertThat(playTime.rest(at(EIGHT_HOURS - 0.5))).isEmpty();
    }

    @Test
    void aTurnAtOrAfterItRests() {
        assertThat(playTime.rest(at(EIGHT_HOURS))).hasValueSatisfying(entry -> assertThat(entry).contains("28800"));
        assertThat(playTime.rest(at(EIGHT_HOURS + 100))).isPresent();
    }
}
