package com.pessimisticit.scarcity.pathfinding;

import com.pessimisticit.scarcity.world.model.ConvexOutline;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Position;
import com.pessimisticit.scarcity.world.model.Segment;
import com.pessimisticit.scarcity.world.model.Shape;
import com.pessimisticit.scarcity.world.model.rules.AreaView;
import java.util.List;
import java.util.Optional;
import java.util.stream.DoubleStream;

/**
 * Where a mover stands for a point somebody picked, a click on a map: the point itself, moved off the walls it is too
 * near for the mover's body. Without that a path to such a point ends at the first touch of the wall, which for a leg
 * along the wall is far from it. Only walls count: a creature may be what was picked.
 */
public record Footing(AreaView areaView, String moverId) {

    /**
     * How often a point is moved off its nearest wall before giving up: off one, off a corner's other one, and
     * rounding.
     */
    private static final int TRIES = 8;

    /** A point this much nearer than it should be, in m, is far enough: rounding. */
    private static final double SLACK = 1e-9;

    /**
     * Where the mover stands for {@code picked}; empty when that is in rock or outside the area's floor. Where it fits
     * nowhere near, {@code picked} as it is: {@link Pathfinder} says how far it gets.
     */
    public Optional<Position> at(Position picked) {
        double radius = areaView.area().wallRadius(areaView.peek(moverId));
        List<List<Position>> walls = Pathfinder.obstacles(areaView.entities(), moverId)
                .map(Entity::shape).filter(Shape.Polygon.class::isInstance)
                .map(shape -> ((Shape.Polygon) shape).vertices())
                .filter(polygon -> FloorGraph.distance(polygon, picked) < 2 * (radius + Pathfinder.MARGIN)).toList();
        double nearest = distance(walls, picked);
        if (nearest == 0.0 || !onFloor(picked)) {
            return Optional.empty();
        }
        if (nearest >= radius) {
            return Optional.of(picked);
        }
        return DoubleStream.of(Pathfinder.MARGIN, Pathfinder.TIGHT)
                .mapToObj(spare -> movedOff(walls, picked, radius + spare))
                .flatMap(Optional::stream).findFirst().or(() -> Optional.of(picked));
    }

    /**
     * An area with no cells is floor wherever no wall is, inside the walls that enclose it (docs/areas.md, "Walls").
     */
    private boolean onFloor(Position point) {
        return areaView.cells().isEmpty() ? isEnclosed(point) : areaView.cells().values().stream()
                .anyMatch(cell -> cell.kind().open() && cell.distanceTo(point) == 0.0);
    }

    /** Whether the area's obstacles reach past {@code point} on each side. */
    private boolean isEnclosed(Position point) {
        List<Shape.BoundingBox> boxes = Pathfinder.obstacles(areaView.entities(), moverId)
                .map(entity -> entity.shape().boundingBox()).toList();
        return boxes.stream().anyMatch(box -> box.minX() <= point.x())
                && boxes.stream().anyMatch(box -> box.maxX() >= point.x())
                && boxes.stream().anyMatch(box -> box.minY() <= point.y())
                && boxes.stream().anyMatch(box -> box.maxY() >= point.y());
    }

    private static double distance(List<List<Position>> walls, Position point) {
        return walls.stream()
                .mapToDouble(wall -> FloorGraph.distance(wall, point))
                .min()
                .orElse(Double.POSITIVE_INFINITY);
    }

    /**
     * {@code picked} moved straight away from its nearest wall until it is {@code keep} from every one; empty when it
     * ends in none or nowhere.
     */
    private static Optional<Position> movedOff(List<List<Position>> walls, Position picked, double keep) {
        Position at = picked;
        for (int i = 0; i < TRIES; i++) {
            Position from = at;
            Position touch = walls.stream().map(wall -> nearestOn(wall, from))
                    .min((left, right) -> Double.compare(left.distanceTo(from), right.distanceTo(from))).orElseThrow();
            double nearest = distance(walls, at);
            if (nearest >= keep - SLACK) {
                return Optional.of(at);
            }
            if (nearest == 0.0) {
                return Optional.empty();
            }
            at = touch.toward(at, keep);
        }
        return Optional.empty();
    }

    /** The point of the polygon's outline nearest {@code point}. */
    private static Position nearestOn(List<Position> polygon, Position point) {
        Position best = polygon.getFirst();
        for (Segment edge : new ConvexOutline(polygon).edges()) {
            Position candidate = edge.nearest(point);
            if (candidate.distanceTo(point) < best.distanceTo(point)) {
                best = candidate;
            }
        }
        return best;
    }
}
