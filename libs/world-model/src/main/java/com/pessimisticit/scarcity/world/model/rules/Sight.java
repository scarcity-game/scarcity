package com.pessimisticit.scarcity.world.model.rules;

import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Position;
import com.pessimisticit.scarcity.world.model.Shape;
import java.util.List;

/**
 * What {@code viewer} perceives (docs/actions.md, "Line of sight"): what it sees within {@code distance} metres past
 * the {@code walls}, and what it feels, close enough to touch. Only walls hide things: creatures and other obstacles
 * don't. Pure, no draws.
 */
public record Sight(Entity viewer, double distance, List<Shape.Polygon> walls) {

    /**
     * The gap, edge to edge, within which an entity is felt whatever is between. A step into something that touches the
     * mover is refused, so its controller has to know of it.
     */
    public static final double FELT = 0.1;

    /** How far out from its centre, as a share of its radius, the sides of an entity are looked at: just inside them. */
    private static final double SIDE = 0.99;

    public Sight {
        walls = List.copyOf(walls);
    }

    /** Whether it perceives {@code entity}, which has a position. */
    public boolean perceives(Entity entity) {
        return feels(entity) || sees(entity);
    }

    private boolean feels(Entity entity) {
        return viewer.position().distanceTo(entity.position()) - radius(viewer) - radius(entity) <= FELT;
    }

    /** Whether a line from its centre reaches {@code entity}'s centre, or either of its sides as seen from there. */
    private boolean sees(Entity entity) {
        Position from = viewer.position();
        Position centre = entity.position();
        double away = from.distanceTo(centre);
        if (away > distance) {
            return false;
        }
        if (clear(centre)) {
            return true;
        }
        double side = SIDE * radius(entity) / away;
        double acrossX = -(centre.y() - from.y()) * side;
        double acrossY = (centre.x() - from.x()) * side;
        return side > 0.0 && (clear(new Position(centre.x() + acrossX, centre.y() + acrossY))
                || clear(new Position(centre.x() - acrossX, centre.y() - acrossY)));
    }

    /** Whether no wall is met before {@code to}. */
    private boolean clear(Position to) {
        Position from = viewer.position();
        double dx = to.x() - from.x();
        double dy = to.y() - from.y();
        return walls.stream().noneMatch(wall -> wall.contact(from, dx, dy, 0.0) < 1.0);
    }

    private static double radius(Entity entity) {
        return entity.radius() == null ? 0.0 : entity.radius();
    }
}
