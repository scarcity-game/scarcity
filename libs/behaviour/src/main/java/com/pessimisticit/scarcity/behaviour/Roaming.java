package com.pessimisticit.scarcity.behaviour;

import com.pessimisticit.scarcity.controller.Choice.Plan;
import com.pessimisticit.scarcity.controller.Choice.Situation;
import com.pessimisticit.scarcity.world.model.Draws;
import java.util.Optional;
import java.util.random.RandomGenerator;

/**
 * With nobody to fight in sight it goes anywhere (#477): up to {@link #TRIES} points are drawn, each by a heading
 * uniform in {@code [0, 2π)} and a distance uniform in {@code [limit/2, limit]} (where {@code limit} is its longest
 * step), and it steps toward the first it has a way to.
 */
record Roaming(Quarry quarry, Paths paths, RandomGenerator rng) implements Behaviour {

    /** How many points are drawn before it gives up. */
    private static final int TRIES = 5;

    @Override
    public Options options(Situation turn) {
        double limit = paths.limit(turn);
        if (quarry.target(turn).isPresent() || limit <= 0.0) {
            return Options.pass(turn);
        }
        for (int i = 1; i <= TRIES; i++) {
            double heading = new Draws(rng).uniform(0.0, Math.TAU).value();
            double distance = new Draws(rng).uniform(limit / 2, limit).value();
            Optional<Plan> step = paths.goAfresh(Paths.Purpose.ROAM, turn,
                    turn.entity().position().toward(heading, distance));
            if (step.isPresent()) {
                return Options.of(turn, step);
            }
        }
        return Options.pass(turn);
    }
}
