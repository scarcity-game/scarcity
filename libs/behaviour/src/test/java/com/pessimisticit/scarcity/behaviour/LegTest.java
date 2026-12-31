package com.pessimisticit.scarcity.behaviour;

import static org.assertj.core.api.Assertions.assertThat;

import com.pessimisticit.scarcity.combat.Arms;
import com.pessimisticit.scarcity.combat.Reach;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Position;
import com.pessimisticit.scarcity.world.model.Prototypes;
import org.junit.jupiter.api.Test;

/** The geometry of a step toward somebody. */
class LegTest {

    private static final Position HERE = new Position(1.0, 1.0);

    @Test
    void aLegIsCutToTheLimitAndNeverOvershoots() {
        Leg leg = new Leg(HERE, new Position(4.0, 5.0));
        assertThat(leg.atMost(2.5)).isEqualTo(new Position(2.5, 3.0));
        assertThat(leg.atMost(9.0)).isEqualTo(leg.to());
        assertThat(new Leg(HERE, HERE).atMost(1.0)).as("no length").isEqualTo(HERE);
    }

    @Test
    void theStandPointIsInReachWithRoomAndOnTheHuntersSide() {
        Entity wolf = Prototypes.standard().get("wolf").withPosition(HERE);
        Entity goblin = Prototypes.standard().get("goblin").withPosition(new Position(6.0, 1.0));
        Entity there = wolf.withPosition(new Stand(wolf, goblin).point(0.0));
        assertThat(new Reach(there, goblin).gap() <= new Arms(there).reach()).isTrue();
        assertThat(new Reach(there, goblin).gap()).isPositive();
        assertThat(there.position().x()).isBetween(1.0, 6.0);
        Entity onTop = goblin.withPosition(HERE);
        assertThat(new Stand(wolf, onTop).point(0.0)).as("in the same place").isNotEqualTo(HERE);
    }
}
