package com.pessimisticit.scarcity.behaviour;

import com.pessimisticit.scarcity.controller.Choice.Plan;
import com.pessimisticit.scarcity.controller.Choice.Situation;
import com.pessimisticit.scarcity.world.model.rules.Wait;
import java.util.Optional;

/** It waits for {@code duration} game seconds, always. */
record Pause(double duration) implements Behaviour {

    @Override
    public Options options(Situation turn) {
        return Options.of(turn, Optional.of(plan()));
    }

    Plan plan() {
        return Plan.of(Wait.INSTANCE.spec(new Wait.Params(duration)));
    }
}
