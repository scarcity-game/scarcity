package com.pessimisticit.scarcity.hunting;

import com.pessimisticit.scarcity.controller.Choice.Plan;
import com.pessimisticit.scarcity.controller.Choice.Situation;
import com.pessimisticit.scarcity.controller.ClearStep;
import com.pessimisticit.scarcity.pathfinding.Pathfinder;
import com.pessimisticit.scarcity.world.model.Draws;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Heard;
import com.pessimisticit.scarcity.world.model.Position;
import com.pessimisticit.scarcity.world.model.rules.Step;
import java.util.Comparator;
import java.util.Optional;
import java.util.random.RandomGenerator;
import java.util.stream.DoubleStream;

/**
 * Where a hunter with nobody to fight in sight goes (#477), planned once per turn (the draws are
 * made once), so that a choice to wait may ask whether there is somewhere to go. First to where it last saw a foe
 * (#1552): the one seen latest, if that was at most {@code maxAge} ago and there is a way. world forgets the place once
 * the hunter has been there,
 * so it looks there once. Else toward the loudest noise it heard at most {@code maxHeardAge} ago (#1586): it knows only
 * the direction, so it steps that way, or, with no way there, as little to a side of it as there is one, and draws
 * nothing. Else it roams: up to {@link #TRIES} points are drawn, each by a heading uniform in
 * {@code [0, 2π)} and a distance uniform in {@code [limit/2, limit]} (where {@code limit} is the
 * step's reach, at most {@code maxDistance}); the draws are not reported. The first point
 * with a way to it ({@link Pathfinder#path}) is stepped toward.
 */
public class Roaming {

    /** How many points are drawn before it gives up and waits. */
    public static final int TRIES = 5;

    private static final double TURN = 2 * Math.PI;

    /** How far off a noise's direction it tries to go, in radians, in this order. */
    private static final double[] SIDES = {0.0, Math.PI / 4, -Math.PI / 4, Math.PI / 2, -Math.PI / 2};

    private final double maxDistance;
    private final double maxAge;
    private final double maxHeardAge;
    private final RandomGenerator rng;
    private final Paths paths;
    private Situation situation;
    private Plan lastPlan;

    /**
     * @param maxDistance the longest step, in metres
     * @param maxAge how long ago, in game seconds, a foe may have been seen to be looked for
     * @param maxHeardAge how long ago, in game seconds, a noise may have been heard to be gone after
     */
    public Roaming(double maxDistance, double maxAge, double maxHeardAge, RandomGenerator rng, Paths paths) {
        this.maxDistance = maxDistance;
        this.maxAge = maxAge;
        this.maxHeardAge = maxHeardAge;
        this.rng = rng;
        this.paths = paths;
    }

    /** The roam for this turn: feasible with a step toward one of these places, or not with why. */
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
        return search(turn, limit).or(() -> listen(turn, limit)).orElseGet(() -> draw(turn, limit));
    }

    /** A step toward where it last saw a foe; empty with none remembered, too long ago or no way there. */
    private Optional<Plan> search(Situation turn, double limit) {
        return turn.memory().lastSeen().stream().findFirst()
                .filter(seen -> turn.turnFrame().since() - seen.time() <= maxAge)
                .flatMap(seen -> step(turn, Paths.Purpose.SEARCH, seen.position(), limit));
    }

    /**
     * A step toward the loudest noise it heard of late; empty with none, or no way to any side of it. A path leads to the
     * floor nearest to a point inside a wall, and its last leg into the wall: a step world refuses, and nothing here is
     * drawn, so it would be planned again for ever. So only a clear step counts.
     */
    private Optional<Plan> listen(Situation turn, double limit) {
        Entity self = turn.entity();
        return turn.memory().heard().stream()
                .filter(noise -> noise.direction() != null && turn.turnFrame().since() - noise.time() <= maxHeardAge)
                .max(Comparator.comparingDouble(Heard::loudness))
                .flatMap(noise -> DoubleStream.of(SIDES)
                        .mapToObj(side -> ClearStep.along(self.position(), noise.direction().angle() + side, limit))
                        .flatMap(point -> toward(turn, Paths.Purpose.NOISE, point, limit).stream())
                        .filter(to -> ClearStep.clear(turn.areaView(), self, to))
                        .findFirst())
                .map(Roaming::stepTo);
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
        return toward(turn, purpose, point, limit).map(Roaming::stepTo);
    }

    /** Where a step along the way to {@code point}, at most {@code limit}, ends; empty with no way there. */
    private Optional<Position> toward(Situation turn, Paths.Purpose purpose, Position point, double limit) {
        Entity self = turn.entity();
        return paths.path(purpose, turn.areaView(), self.id(), point).filter(route -> !route.isEmpty())
                .map(route -> new Leg(self.position(), route.getFirst()).atMost(limit));
    }

    private static Plan stepTo(Position to) {
        return Plan.of(Step.INSTANCE.spec(new Step.Params(to)));
    }
}
