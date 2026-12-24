package com.pessimisticit.scarcity.brawler;

import com.pessimisticit.scarcity.combat.Strike;
import com.pessimisticit.scarcity.controller.Choice.Situation;
import com.pessimisticit.scarcity.controller.Hostiles;
import com.pessimisticit.scarcity.pathfinding.Pathfinder;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Position;
import com.pessimisticit.scarcity.world.model.rules.AreaView;
import com.pessimisticit.scarcity.world.model.rules.Contacts;
import com.pessimisticit.scarcity.world.model.rules.RayCast;
import java.util.List;
import java.util.Optional;
import java.util.stream.DoubleStream;
import org.springframework.stereotype.Component;

/**
 * Whom the brawler goes for and the way to them, worked out once per turn (every choice plans
 * before the draw) from the turn's {@link Situation}: the nearest creature in range it is hostile
 * to ({@link Hostiles#nearest}).
 */
@Component
public class Quarry {

    /** Where round its target it may stand: turns from the straight way there, nearest first. */
    private static final double[] TURNS = {0.0, Math.PI / 4, -Math.PI / 4, Math.PI / 2, -Math.PI / 2,
        3 * Math.PI / 4, -3 * Math.PI / 4, Math.PI};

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
     * speed or no way there. With a wall in the way of its body between that point and the target, it goes
     * to the first point round the target, {@link #TURNS} away, that has none. One search does: its body
     * can pass from any such point to any other by way of the target, so there is a way to all or none.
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
        AreaView areaView = turn.areaView();
        double wallRadius = Contacts.wallRadius(areaView.area(), self);
        Position straight = standAt(self, target);
        Position stand = DoubleStream.of(TURNS).mapToObj(angle -> turned(straight, target.position(), angle))
                .filter(point -> RayCast.wallBetween(areaView, target, self.withPosition(point), wallRadius).isEmpty())
                .findFirst().orElse(straight);
        return paths.path(Paths.Purpose.QUARRY, areaView, self.id(), stand);
    }

    /** {@code point} turned by {@code angle} about {@code centre}. */
    private static Position turned(Position point, Position centre, double angle) {
        double dx = point.x() - centre.x();
        double dy = point.y() - centre.y();
        return new Position(centre.x() + dx * Math.cos(angle) - dy * Math.sin(angle),
                centre.y() + dx * Math.sin(angle) + dy * Math.cos(angle));
    }
}
