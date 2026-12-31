package com.pessimisticit.scarcity.behaviour;

import com.pessimisticit.scarcity.combat.Strike;
import com.pessimisticit.scarcity.controller.Choice.Plan;
import com.pessimisticit.scarcity.controller.Choice.Situation;
import java.util.Optional;

/** It strikes its {@link Quarry} whenever that is in reach. */
record Blow(Quarry quarry) implements Behaviour {

    @Override
    public Options options(Situation turn) {
        return Options.of(turn, plan(turn));
    }

    Optional<Plan> plan(Situation turn) {
        return turn.entity().actions().contains(Strike.NAME)
                ? quarry.inReach(turn).map(target -> Plan.of(Strike.specFor(target.id()))) : Optional.empty();
    }
}
