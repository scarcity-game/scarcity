package com.pessimisticit.scarcity.brawler;

import com.pessimisticit.scarcity.controller.Choice.Plan;
import com.pessimisticit.scarcity.controller.Choice.Situation;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Position;
import com.pessimisticit.scarcity.world.model.Stairs;
import com.pessimisticit.scarcity.world.model.rules.Pursuit;
import com.pessimisticit.scarcity.world.model.rules.Step;
import com.pessimisticit.scarcity.world.model.rules.Traverse;
import java.util.List;
import java.util.Optional;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

/**
 * After whoever left by the stairs (docs/actions.md, "Pursuit"), planned once per turn and shared by the choices: with
 * nobody to fight in range and a fresh trail ({@link Pursuit#trail}), {@code traverse} the stairs once they are within
 * {@link Traverse#REACH}, else {@code step} toward them.
 */
@Component
public class Trail {

    private final Quarry quarry;
    private final Paths paths;
    private final double maxDistance;
    private Situation situation;
    private Plan lastPlan;

    @Autowired
    public Trail(Quarry quarry, Paths paths, BrawlerProperties brawlerProperties) {
        this.quarry = quarry;
        this.paths = paths;
        this.maxDistance = brawlerProperties.stepSettings().maxDistance();
    }

    /** This turn's {@code traverse} or {@code step} after someone, or why there is none. */
    public synchronized Plan plan(Situation turn) {
        if (turn != situation) {
            lastPlan = follow(turn);
            situation = turn;
        }
        return lastPlan;
    }

    /** {@link #plan} when it is the action {@code name}; else not feasible. */
    Plan plan(Situation turn, String name) {
        Plan plan = plan(turn);
        return !plan.feasible() || plan.actionSpec().type().equals(name) ? plan
                : Plan.none("the way after it is a " + plan.actionSpec().type());
    }

    private Plan follow(Situation turn) {
        if (quarry.target(turn).isPresent()) {
            return Plan.none("there is somebody to fight");
        }
        Entity self = turn.entity();
        double now = turn.areaView().area().time();
        Optional<Stairs> trail = new Pursuit(turn.areaView(), turn.factions(), now).trail(self);
        if (trail.isEmpty()) {
            return Plan.none("nobody to follow");
        }
        Position to = trail.get().position();
        if (self.position().distanceTo(to) <= Traverse.REACH) {
            return Plan.of(Traverse.specFor(new Traverse.Params(trail.get().id())));
        }
        double limit = Math.min(maxDistance, Step.reach(self));
        Optional<List<Position>> route = paths.path(Paths.Purpose.TRAIL, turn.areaView(), self.id(), to);
        if (limit <= 0.0 || route.isEmpty() || route.get().isEmpty()) {
            return Plan.none("no way to " + trail.get().id());
        }
        return Plan.of(Step.INSTANCE.spec(new Step.Params(
                ChaseChoice.toward(self.position(), route.get().getFirst(), limit))));
    }
}
