package com.pessimisticit.scarcity.behaviour;

import com.pessimisticit.scarcity.controller.Choice.Plan;
import com.pessimisticit.scarcity.controller.Choice.Situation;
import com.pessimisticit.scarcity.world.model.Creature;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Position;
import com.pessimisticit.scarcity.world.model.Stash;
import com.pessimisticit.scarcity.world.model.rules.PickUp;
import java.util.Comparator;
import java.util.Optional;

/**
 * Going for a prize (docs/items.md, "The prize"): one that sees a stash with one in it leaves everything else, goes
 * there and picks it up. With no way there now, it lets the turn pass.
 */
record Grab(Paths paths) implements Behaviour {

    @Override
    public Options options(Situation turn) {
        Entity self = turn.entity();
        if (!self.actions().contains(PickUp.NAME) || self instanceof Creature creature && creature.might() != null) {
            return Options.pass(turn);
        }
        Position from = self.position();
        return Options.of(turn, turn.areaView().entities().values().stream()
                .filter(Stash.class::isInstance).map(Stash.class::cast).filter(stash -> stash.prize() != null)
                .min(Comparator.comparingDouble(stash -> stash.position().distanceTo(from)))
                .flatMap(stash -> stash.position().distanceTo(from) <= PickUp.REACH
                        ? Optional.of(Plan.of(PickUp.spec(stash.prize())))
                        : paths.go(Paths.Purpose.PRIZE, turn, stash.position())));
    }
}
