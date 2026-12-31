package com.pessimisticit.scarcity.behaviour;

import com.pessimisticit.scarcity.controller.Choice.Plan;
import com.pessimisticit.scarcity.controller.Choice.Situation;
import com.pessimisticit.scarcity.world.model.rules.Step;

/** It steps toward its {@link Quarry}, round what is in the way. */
record Chase(Quarry quarry) implements Behaviour {

    @Override
    public Options options(Situation turn) {
        return Options.of(turn, quarry.step(turn).map(to -> Plan.of(Step.INSTANCE.spec(new Step.Params(to)))));
    }
}
