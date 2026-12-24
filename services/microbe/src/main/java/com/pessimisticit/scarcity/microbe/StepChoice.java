package com.pessimisticit.scarcity.microbe;

import com.pessimisticit.scarcity.combat.Strike;
import com.pessimisticit.scarcity.controller.Choice;
import com.pessimisticit.scarcity.controller.ClearStep;
import com.pessimisticit.scarcity.world.model.Draws;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Position;
import com.pessimisticit.scarcity.world.model.mob.Species;
import com.pessimisticit.scarcity.world.model.rules.Step;
import java.util.Optional;
import java.util.random.RandomGenerator;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

/**
 * {@code step} a short way, clear as the area is this turn ({@link ClearStep}). A creature whose species drifts
 * ({@link Species#drifts}) and that senses someone it is hostile to goes roughly their way: a heading drawn around the
 * straight line to them, with no thought for walls. Any other, or one with no clear step that way, wanders on a heading
 * drawn uniformly. Not feasible with someone to strike in reach, or with no clear step: then it waits (#316).
 */
@Component
public final class StepChoice implements Choice {

    /** How many headings toward its prey are drawn before it wanders instead. */
    static final int DRIFT_TRIES = 5;

    private final double maxDistance;
    private final double driftSd;
    private final RandomGenerator rng;

    @Autowired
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
        double distance = Math.min(maxDistance, Step.reach(self));
        return drift(situation, distance).orElseGet(() -> ClearStep.anyHeading(situation, rng, distance));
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
        return new Prey(situation).sensed().filter(prey -> Strike.gap(self, prey) > Strike.reach(self)).flatMap(prey -> {
            Position from = self.position();
            Position to = prey.position();
            double straight = Math.atan2(to.y() - from.y(), to.x() - from.x());
            double length = Math.min(distance, Strike.gap(self, prey) - Strike.reach(self) / 2);
            for (int i = 0; i < DRIFT_TRIES; i++) {
                double heading = Draws.gaussian(rng, straight, driftSd).value();
                Position point = ClearStep.along(from, heading, length);
                if (ClearStep.clear(situation.areaView(), self, point)) {
                    return Optional.of(Plan.of(Step.INSTANCE.spec(new Step.Params(point))));
                }
            }
            return Optional.empty();
        });
    }
}
