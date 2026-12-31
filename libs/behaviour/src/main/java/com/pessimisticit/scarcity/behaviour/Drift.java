package com.pessimisticit.scarcity.behaviour;

import com.pessimisticit.scarcity.combat.Arms;
import com.pessimisticit.scarcity.combat.Reach;
import com.pessimisticit.scarcity.combat.Strike;
import com.pessimisticit.scarcity.controller.Choice.Plan;
import com.pessimisticit.scarcity.controller.Choice.Situation;
import com.pessimisticit.scarcity.world.model.Draws;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Position;
import com.pessimisticit.scarcity.world.model.mob.Species;
import com.pessimisticit.scarcity.world.model.rules.Step;
import java.util.List;
import java.util.Optional;
import java.util.random.RandomGenerator;

/**
 * A creature whose species drifts ({@link Species#drifts}) and that senses its {@link Quarry} goes roughly their way: a
 * short clear step on a heading drawn around the straight line to them (gaussian, {@code sd} radians), with no thought
 * for walls, ending no nearer than half its reach.
 */
record Drift(Quarry quarry, Paths paths, double sd, RandomGenerator rng) implements Behaviour {

    /** How many headings are drawn before it lets the turn pass. */
    private static final int TRIES = 5;

    @Override
    public Options options(Situation turn) {
        Entity self = turn.entity();
        if (!(self instanceof Species species && species.drifts())
                || !self.actions().containsAll(List.of(Strike.NAME, Step.INSTANCE.name()))) {
            return Options.pass(turn);
        }
        return Options.of(turn, quarry.target(turn).filter(prey -> senses(self, prey))
                .flatMap(prey -> toward(turn, prey)));
    }

    /** Whether it senses {@code prey}, and isn't as near as its reach already, with a wall between them. */
    private static boolean senses(Entity self, Entity prey) {
        return (self.vision() == null || prey.position().distanceTo(self.position()) <= self.vision())
                && new Reach(self, prey).gap() > new Arms(self).reach();
    }

    private Optional<Plan> toward(Situation turn, Entity prey) {
        Position from = turn.entity().position();
        double straight = from.angleTo(prey.position());
        double length = Math.min(paths.limit(turn),
                new Reach(turn.entity(), prey).gap() - new Arms(turn.entity()).reach() / 2);
        for (int i = 0; i < TRIES; i++) {
            Position point = from.toward(new Draws(rng).gaussian(straight, sd).value(), length);
            if (turn.clearStep(point)) {
                return Optional.of(Plan.of(Step.INSTANCE.spec(new Step.Params(point))));
            }
        }
        return Optional.empty();
    }
}
