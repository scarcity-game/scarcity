package com.pessimisticit.scarcity.behaviour;

import com.pessimisticit.scarcity.controller.Choice.Situation;
import com.pessimisticit.scarcity.world.model.Draws;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Mind;
import com.pessimisticit.scarcity.world.model.Mind.Mode;
import com.pessimisticit.scarcity.world.model.mob.Species;
import java.util.random.RandomGenerator;

/**
 * Whether it flees: from when its hp falls below its nerve until it has healed to {@code until} of its max. The nerve
 * is drawn once for each mob around its species' ({@link Species#fleesBelow}) and kept in its {@link Mind}. It only
 * sets the {@link Mode}, so it lets every turn pass; {@link Flee} does the running.
 */
record Nerve(double until, RandomGenerator rng) implements Behaviour {

    /** How much mobs of one species differ in nerve: the draw's sd, as a share of the species' value. */
    private static final double SPREAD = 0.2;

    @Override
    public Options options(Situation turn) {
        double now = turn.turnFrame().since();
        Mind mind = turn.mind();
        if (mind.nerve() == null) {
            mind = mind.in(Mode.HUNT, now).leaving(mind.left()).withNerve(draw(turn.entity()));
        }
        double share = new Health(turn).share();
        if (share < (mind.mode() == Mode.FLEE ? until : mind.nerve())) {
            return Options.pass(mind.in(Mode.FLEE, now).toward(mind.goal()).leaving(mind.left()));
        }
        return Options.pass(mind.mode() == Mode.FLEE ? mind.in(Mode.HUNT, now) : mind);
    }

    /** The share of its max hp below which this one flees, varied around its species'. */
    private double draw(Entity self) {
        double usual = self instanceof Species species ? species.fleesBelow() : 0.0;
        return usual > 0.0 ? new Draws(rng).vary(usual, SPREAD).value() : 0.0;
    }
}
