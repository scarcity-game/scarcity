package com.pessimisticit.scarcity.hunting;

import com.pessimisticit.scarcity.controller.Choice.Situation;
import com.pessimisticit.scarcity.controller.Hostiles;
import com.pessimisticit.scarcity.pathfinding.Pathfinder;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Position;
import com.pessimisticit.scarcity.world.model.rules.Step;
import java.util.List;
import java.util.Optional;

/**
 * Whom a hunter goes for and the way to them, worked out once per turn (every choice plans
 * before the draw) from the turn's {@link Situation}: the nearest creature in range it is hostile
 * to ({@link Hostiles#nearest}).
 */
public class Quarry {

    private Situation situation;
    private Entity lastTarget;
    private List<Position> lastRoute;
    private final Paths paths;

    public Quarry(Paths paths) {
        this.paths = paths;
        this.lastTarget = null;
    }

    /** The creature to fight this turn, if there is one in range. */
    public synchronized Optional<Entity> target(Situation turn) {
        if (turn != situation) {
            lastTarget = new Hostiles(turn).nearest().orElse(null);
            lastRoute = null;
            situation = turn;
        }
        return Optional.ofNullable(lastTarget);
    }

    /**
     * The waypoints to where the hunter stands to strike the target ({@link Stand}), round every
     * wall and other obstacle as they are this turn ({@link Pathfinder}); empty with no target, no
     * speed or no way there. One search does for all the points it might stand at: its body can pass from any of them to any
     * other by way of the target, so there is a way to all or none.
     */
    public synchronized Optional<List<Position>> route(Situation turn) {
        Optional<Entity> target = target(turn);
        if (lastRoute == null) {
            lastRoute = target.flatMap(entity -> plan(turn, entity)).filter(route -> !route.isEmpty()).orElse(null);
        }
        return Optional.ofNullable(lastRoute);
    }

    /**
     * Where this turn's step along {@link #route} ends, at most {@code maxDistance} metres and its reach away. Empty with
     * no way, or when world would refuse the step ({@link Leg#step}): then somebody is in the way, and waiting gives
     * them their turn to move.
     */
    public Optional<Position> step(Situation turn, double maxDistance) {
        double limit = Math.min(maxDistance, Step.reach(turn.entity()));
        return route(turn).flatMap(route -> route.stream().findFirst())
                .flatMap(corner -> new Leg(turn.entity().position(), corner).step(turn.areaView(), turn.entity().id(), limit));
    }

    private Optional<List<Position>> plan(Situation turn, Entity target) {
        Entity self = turn.entity();
        if (self.speed() == null || self.radius() == null) {
            return Optional.empty();
        }
        return paths.path(Paths.Purpose.QUARRY, turn.areaView(), self.id(), new Stand(self, target).clearOf(turn.areaView()));
    }
}
