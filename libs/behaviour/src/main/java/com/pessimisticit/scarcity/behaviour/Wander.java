package com.pessimisticit.scarcity.behaviour;

import com.pessimisticit.scarcity.controller.Choice.Plan;
import com.pessimisticit.scarcity.controller.Choice.Situation;
import com.pessimisticit.scarcity.world.model.rules.Step;
import java.util.Optional;
import java.util.random.RandomGenerator;

/** It takes a short clear step on a drawn heading ({@link Situation#anyClearStep}), whoever is near. */
record Wander(Paths paths, RandomGenerator rng) implements Behaviour {

    @Override
    public Options options(Situation turn) {
        if (!turn.entity().actions().contains(Step.INSTANCE.name())) {
            return Options.pass(turn);
        }
        return Options.of(turn, Optional.of(turn.anyClearStep(rng, paths.limit(turn))).filter(Plan::feasible));
    }
}
