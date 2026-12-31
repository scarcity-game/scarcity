package com.pessimisticit.scarcity.behaviour;

import com.pessimisticit.scarcity.controller.Choice.Plan;
import com.pessimisticit.scarcity.controller.Choice.Situation;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.rules.Pursuit;
import com.pessimisticit.scarcity.world.model.rules.Traverse;
import java.util.Optional;

/**
 * After whoever left by the stairs (docs/actions.md, "Pursuit"): with nobody to fight in range and a fresh trail
 * ({@link Pursuit#trail}), {@code traverse} the stairs once they are within {@link Traverse#REACH}, else {@code step}
 * toward them.
 */
record Trail(Quarry quarry, Paths paths) implements Behaviour {

    @Override
    public Options options(Situation turn) {
        if (quarry.target(turn).isPresent()) {
            return Options.pass(turn);
        }
        Entity self = turn.entity();
        return Options.of(turn, new Pursuit(turn.areaView(), turn.factions(), turn.areaView().area().time()).trail(self)
                .flatMap(stairs -> self.position().distanceTo(stairs.position()) <= Traverse.REACH
                        ? Optional.of(Plan.of(new Traverse.Params(stairs.id()).spec()))
                        : paths.go(Paths.Purpose.TRAIL, turn, stairs.position())));
    }
}
