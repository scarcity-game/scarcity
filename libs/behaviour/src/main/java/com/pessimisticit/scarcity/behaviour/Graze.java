package com.pessimisticit.scarcity.behaviour;

import com.pessimisticit.scarcity.controller.Choice.Plan;
import com.pessimisticit.scarcity.controller.Choice.Situation;
import com.pessimisticit.scarcity.world.model.Draws;
import com.pessimisticit.scarcity.world.model.Position;
import com.pessimisticit.scarcity.world.model.rules.Step;
import java.util.Optional;
import java.util.random.RandomGenerator;

/**
 * It takes a clear step of at most {@code distance} metres on a drawn heading, never nearer to anyone it is hostile to,
 * nor to where it last saw them: else it would walk up to somebody who stands still, or back to whom it fled from.
 */
record Graze(Paths paths, double distance, RandomGenerator rng) implements Behaviour {

    @Override
    public Options options(Situation turn) {
        Position from = turn.entity().position();
        double length = Math.min(distance, paths.limit(turn));
        for (int i = 0; i < Situation.HEADING_TRIES; i++) {
            Position to = from.toward(new Draws(rng).uniform(0.0, Math.TAU).value(), length);
            if (turn.memory().lastSeen().stream().allMatch(seen -> away(seen.position(), from, to))
                    && turn.clearStep(to)) {
                return Options.of(turn, Optional.of(Plan.of(Step.INSTANCE.spec(new Step.Params(to)))));
            }
        }
        return Options.pass(turn);
    }

    private static boolean away(Position foe, Position from, Position to) {
        return foe.distanceTo(to) >= foe.distanceTo(from);
    }
}
