package com.pessimisticit.scarcity.brawler;

import com.pessimisticit.scarcity.controller.Choice.Plan;
import com.pessimisticit.scarcity.controller.Choice.Situation;
import com.pessimisticit.scarcity.controller.ClearStep;
import com.pessimisticit.scarcity.pathfinding.Pathfinder;
import com.pessimisticit.scarcity.world.model.Draws;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Position;
import com.pessimisticit.scarcity.world.model.rules.Step;
import java.util.List;
import java.util.Optional;
import java.util.random.RandomGenerator;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

/**
 * Where a brawler with nobody in range goes (#477): the roam, planned once per turn (the draws are
 * made once) and shared by {@link RoamChoice} and {@link WaitChoice}, which waits only when there is
 * nowhere to roam to. Up to {@link #TRIES} points are drawn, each by a heading uniform in
 * {@code [0, 2π)} and a distance uniform in {@code [limit/2, limit]} (where {@code limit} is the
 * step's reach, at most {@code brawler.step.max-distance}); the draws are not reported. The first point
 * with a way to it ({@link Pathfinder#path}) is stepped toward.
 */
@Component
public class Roaming {

    /** How many points are drawn before it gives up and waits. */
    public static final int TRIES = 5;

    private static final double TURN = 2 * Math.PI;

    private final double maxDistance;
    private final RandomGenerator rng;
    private final Paths paths;
    private Situation situation;
    private Plan lastPlan;

    @Autowired
    public Roaming(BrawlerProperties brawlerProperties, RandomGenerator rng, Paths paths) {
        this(brawlerProperties.stepSettings().maxDistance(), rng, paths);
    }

    Roaming(double maxDistance, RandomGenerator rng, Paths paths) {
        this.maxDistance = maxDistance;
        this.rng = rng;
        this.paths = paths;
    }

    /** The roam for this turn: feasible with a step toward a drawn point, or not with why. */
    public synchronized Plan plan(Situation turn) {
        if (turn != situation) {
            lastPlan = draw(turn);
            situation = turn;
        }
        return lastPlan;
    }

    private Plan draw(Situation turn) {
        Entity self = turn.entity();
        double limit = Math.min(maxDistance, Step.reach(self));
        if (self.radius() == null || limit <= 0.0) {
            return Plan.none("cannot step");
        }
        for (int i = 1; i <= TRIES; i++) {
            double heading = Draws.uniform(rng, 0.0, TURN).value();
            double distance = Draws.uniform(rng, limit / 2, limit).value();
            Position point = ClearStep.along(self.position(), heading, distance);
            Optional<List<Position>> route = paths.path(Paths.Purpose.ROAM, turn.areaView(), self.id(), point);
            if (route.isPresent() && !route.get().isEmpty()) {
                Position to = ChaseChoice.toward(self.position(), route.get().getFirst(), limit);
                return Plan.of(Step.INSTANCE.spec(new Step.Params(to)));
            }
        }
        return Plan.none("no way to any of " + TRIES + " points");
    }
}
