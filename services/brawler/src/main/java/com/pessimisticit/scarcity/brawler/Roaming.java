package com.pessimisticit.scarcity.brawler;

import com.pessimisticit.scarcity.controller.Choice.Plan;
import com.pessimisticit.scarcity.controller.Choice.Situation;
import com.pessimisticit.scarcity.controller.ClearStep;
import com.pessimisticit.scarcity.pathfinding.Pathfinder;
import com.pessimisticit.scarcity.world.model.Draws;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Position;
import com.pessimisticit.scarcity.world.model.rules.Step;
import java.util.Optional;
import java.util.random.RandomGenerator;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

/**
 * Where a brawler with nobody to fight in sight goes (#477), planned once per turn (the draws are
 * made once) and shared by {@link RoamChoice} and {@link WaitChoice}, which waits only when there is
 * nowhere to go. First to where it last saw a foe (#1552): the one seen latest, if that was at most
 * {@code brawler.search.max-age} ago and there is a way. world forgets the place once the brawler has been there,
 * so it looks there once. Else it roams: up to {@link #TRIES} points are drawn, each by a heading uniform in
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
    private final double maxAge;
    private final RandomGenerator rng;
    private final Paths paths;
    private Situation situation;
    private Plan lastPlan;

    @Autowired
    public Roaming(BrawlerProperties brawlerProperties, RandomGenerator rng, Paths paths) {
        this(brawlerProperties.stepSettings().maxDistance(), brawlerProperties.searchSettings().maxAge(), rng, paths);
    }

    Roaming(double maxDistance, double maxAge, RandomGenerator rng, Paths paths) {
        this.maxDistance = maxDistance;
        this.maxAge = maxAge;
        this.rng = rng;
        this.paths = paths;
    }

    /** The roam for this turn: feasible with a step toward a drawn point, or not with why. */
    public synchronized Plan plan(Situation turn) {
        if (turn != situation) {
            lastPlan = go(turn);
            situation = turn;
        }
        return lastPlan;
    }

    private Plan go(Situation turn) {
        Entity self = turn.entity();
        double limit = Math.min(maxDistance, Step.reach(self));
        if (self.radius() == null || limit <= 0.0) {
            return Plan.none("cannot step");
        }
        return search(turn, limit).orElseGet(() -> draw(turn, limit));
    }

    /** A step toward where it last saw a foe; empty with none remembered, too long ago or no way there. */
    private Optional<Plan> search(Situation turn, double limit) {
        return turn.memory().lastSeen().stream().findFirst()
                .filter(seen -> turn.turnFrame().since() - seen.time() <= maxAge)
                .flatMap(seen -> step(turn, Paths.Purpose.SEARCH, seen.position(), limit));
    }

    private Plan draw(Situation turn, double limit) {
        Entity self = turn.entity();
        for (int i = 1; i <= TRIES; i++) {
            double heading = Draws.uniform(rng, 0.0, TURN).value();
            double distance = Draws.uniform(rng, limit / 2, limit).value();
            Optional<Plan> step = step(turn, Paths.Purpose.ROAM, ClearStep.along(self.position(), heading, distance), limit);
            if (step.isPresent()) {
                return step.get();
            }
        }
        return Plan.none("no way to any of " + TRIES + " points");
    }

    /** A step along the way to {@code point}, at most {@code limit}; empty with no way there. */
    private Optional<Plan> step(Situation turn, Paths.Purpose purpose, Position point, double limit) {
        Entity self = turn.entity();
        return paths.path(purpose, turn.areaView(), self.id(), point).filter(route -> !route.isEmpty())
                .map(route -> ChaseChoice.toward(self.position(), route.getFirst(), limit))
                .map(to -> Plan.of(Step.INSTANCE.spec(new Step.Params(to))));
    }
}
