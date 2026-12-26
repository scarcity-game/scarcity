package com.pessimisticit.scarcity.microbe;

import com.pessimisticit.scarcity.combat.Arms;
import com.pessimisticit.scarcity.combat.Reach;
import com.pessimisticit.scarcity.controller.Choice;
import com.pessimisticit.scarcity.world.model.Draws;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Position;
import com.pessimisticit.scarcity.world.model.mob.Species;
import com.pessimisticit.scarcity.world.model.rules.Step;
import java.util.Optional;
import java.util.random.RandomGenerator;

/**
 * {@code step} a short way, clear as the area is this turn ({@link Situation#clearStep}). A creature whose species
 * drifts ({@link Species#drifts}) and that senses someone it is hostile to goes roughly their way: a heading drawn
 * around the straight line to them, with no thought for walls. Any other, or one with no clear step that way, wanders
 * on a heading drawn uniformly. Not feasible with someone to strike in reach, or with no clear step: then it waits
 * (#316).
 */
public final class StepChoice implements Choice {

    /** How many headings toward its prey are drawn before it wanders instead. */
    static final int DRIFT_TRIES = 5;

    private final double maxDistance;
    private final double driftSd;
    private final RandomGenerator rng;

    public StepChoice(MicrobeProperties microbeProperties, RandomGenerator rng) {
        this(microbeProperties.stepSettings().distance(), microbeProperties.stepSettings().driftSd(), rng);
    }

    StepChoice(double maxDistance, double driftSd, RandomGenerator rng) {
        this.maxDistance = maxDistance;
        this.driftSd = driftSd;
        this.rng = rng;
    }

    @Override
    public String name() {
        return Step.INSTANCE.name();
    }

    @Override
    public Plan plan(Situation situation) {
        if (new Prey(situation).inReach().isPresent()) {
            return Plan.none("there is somebody to strike");
        }
        Entity self = situation.entity();
        double distance = Math.min(maxDistance, self.stepLimit());
        return drift(situation, distance).orElseGet(() -> situation.anyClearStep(rng, distance));
    }

    /**
     * A clear step toward its prey, ending no nearer than half its reach; empty when it doesn't drift, finds none, or
     * is as near as its reach already, with a wall between them.
     */
    private Optional<Plan> drift(Situation situation, double distance) {
        Entity self = situation.entity();
        if (!(self instanceof Species species && species.drifts())) {
            return Optional.empty();
        }
        double reach = new Arms(self).reach();
        return new Prey(situation).sensed().filter(prey -> new Reach(self, prey).gap() > reach).flatMap(prey -> {
            Position from = self.position();
            Position to = prey.position();
            double straight = Math.atan2(to.y() - from.y(), to.x() - from.x());
            double length = Math.min(distance, new Reach(self, prey).gap() - reach / 2);
            for (int i = 0; i < DRIFT_TRIES; i++) {
                double heading = new Draws(rng).gaussian(straight, driftSd).value();
                Position point = from.toward(heading, length);
                if (situation.clearStep(point)) {
                    return Optional.of(Plan.of(Step.INSTANCE.spec(new Step.Params(point))));
                }
            }
            return Optional.empty();
        });
    }
}
