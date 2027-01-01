package com.pessimisticit.scarcity.grazer;

import static org.assertj.core.api.Assertions.assertThat;

import com.pessimisticit.scarcity.behaviour.Arena;
import com.pessimisticit.scarcity.behaviour.TestBehaviours;
import com.pessimisticit.scarcity.world.model.Position;
import java.util.SplittableRandom;
import org.junit.jupiter.api.Test;

/** Those behind the one that fights go round it to a free side of their foe (#1778). */
class GoingRoundTest {

    @Test
    void fourInFileAllComeToStrike() {
        Arena arena = new Arena(12, 12, (column, row) -> false).hero(new Position(6.0, 6.0));
        for (int i = 0; i < 4; i++) {
            arena.mob("wild-boar", new Position(4.8 - 0.8 * i, 6.0));
        }
        arena.play(new Grazer().intelligence(new TestBehaviours().drawing(new SplittableRandom(1))), 25);
        assertThat(arena.inReach()).isEqualTo(4);
    }
}
