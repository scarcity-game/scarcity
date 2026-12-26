package com.pessimisticit.scarcity.microbe;

import com.pessimisticit.scarcity.combat.Reach;
import com.pessimisticit.scarcity.combat.Strike;
import com.pessimisticit.scarcity.controller.Choice.Situation;
import com.pessimisticit.scarcity.controller.Hostiles;
import com.pessimisticit.scarcity.world.model.Entity;
import java.util.Optional;

/**
 * Whom the creature whose turn it is is after, if it can strike ({@link Hostiles#nearest}); one that can't (a mouse) is
 * after nobody.
 */
record Prey(Situation situation) {

    /** The one it strikes this turn: the nearest it is hostile to, when that is in reach and not behind a wall. */
    Optional<Entity> inReach() {
        return nearest().filter(prey -> new Reach(situation.entity(), prey).inReach(situation.areaView()));
    }

    /** The one it senses this turn: the nearest it is hostile to, when that is within its vision. */
    Optional<Entity> sensed() {
        Entity self = situation.entity();
        return nearest().filter(prey -> self.vision() == null
                || prey.position().distanceTo(self.position()) <= self.vision());
    }

    private Optional<Entity> nearest() {
        return situation.entity().actions().contains(Strike.NAME)
                ? new Hostiles(situation).nearest()
                : Optional.empty();
    }
}
