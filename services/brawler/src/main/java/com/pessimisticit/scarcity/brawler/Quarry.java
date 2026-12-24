package com.pessimisticit.scarcity.brawler;

import com.pessimisticit.scarcity.combat.Strike;
import com.pessimisticit.scarcity.controller.Choice.Situation;
import com.pessimisticit.scarcity.controller.Hostiles;
import com.pessimisticit.scarcity.pathfinding.Pathfinder;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Position;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Component;

/**
 * Whom the brawler goes for and the way to them, worked out once per turn (every choice plans
 * before the draw) from the turn's {@link Situation}: the nearest creature in range it is hostile
 * to ({@link Hostiles#nearest}).
 */
@Component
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
     * The waypoints to where the brawler stands to strike the target ({@link #standAt}), round every
     * wall and other obstacle as they are this turn ({@link Pathfinder}); empty with no target, no
     * speed or no way there.
     */
    public synchronized Optional<List<Position>> route(Situation turn) {
        Optional<Entity> target = target(turn);
        if (lastRoute == null) {
            lastRoute = target.flatMap(entity -> plan(turn, entity)).filter(route -> !route.isEmpty()).orElse(null);
        }
        return Optional.ofNullable(lastRoute);
    }

    /**
     * The point on the line from {@code target} to {@code self} where the gap between them is half
     * {@code self}'s reach: in reach, with room for the target to move a little.
     */
    static Position standAt(Entity self, Entity target) {
        Position from = target.position();
        Position to = self.position();
        double distance = from.distanceTo(to);
        double stand = self.radius() + target.radius() + Strike.reach(self) / 2;
        if (distance == 0.0) {
            return new Position(from.x() + stand, from.y());
        }
        return new Position(from.x() + (to.x() - from.x()) * stand / distance,
                from.y() + (to.y() - from.y()) * stand / distance);
    }

    private Optional<List<Position>> plan(Situation turn, Entity target) {
        Entity self = turn.entity();
        if (self.speed() == null || self.radius() == null) {
            return Optional.empty();
        }
        return paths.path(Paths.Purpose.QUARRY, turn.areaView(), self.id(), standAt(self, target));
    }
}
