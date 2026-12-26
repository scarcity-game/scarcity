package com.pessimisticit.scarcity.world.model.rules;

import com.pessimisticit.scarcity.world.model.Capacity;
import com.pessimisticit.scarcity.world.model.Cell;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Position;
import com.pessimisticit.scarcity.world.model.Shape;
import java.util.Collection;
import java.util.List;
import java.util.stream.Stream;

/**
 * One look round an area from where {@code viewer} stands (docs/actions.md, "Line of sight"): which of its entities and
 * cells it perceives. The same for a mob's turn and for what a player is shown. Pure, no draws.
 */
public final class LookRound {

    private final double range;
    private final List<Cell> inRange;
    private final Sight sight;

    /**
     * @param range how far, in metres, it is told of anything; it sees no farther than its own {@code vision}
     * @param time the game time it looks at
     * @param entities the area's entities, walls included
     * @param cells the area's cells
     */
    public LookRound(Entity viewer, double range, double time, Collection<Entity> entities, Collection<Cell> cells) {
        this.range = range;
        Position at = viewer.position();
        this.inRange = cells.stream().filter(cell -> cell.distanceTo(at) <= range).toList();
        double distance = viewer.vision() == null ? range
                : Math.min(range, viewer.changed(Capacity.VISION, viewer.vision(), time));
        this.sight = new Sight(viewer, distance, opaque(inRange, entities));
    }

    /** What can't be seen through: the wall cells in range, and the walls with no cell. */
    private static List<Shape.Polygon> opaque(List<Cell> cells, Collection<Entity> entities) {
        Stream<List<Position>> ofCells = cells.stream().filter(cell -> cell.kind() == Cell.Kind.WALL)
                .map(Cell::polygon);
        Stream<List<Position>> bare = entities.stream()
                .filter(entity -> entity.cell() == null && entity.polygon() != null && !entity.overlap())
                .map(Entity::polygon);
        return Stream.concat(ofCells, bare).map(Shape.Polygon::new).toList();
    }

    public Sight sight() {
        return sight;
    }

    /** The cells within range, perceived or not. */
    public List<Cell> inRange() {
        return inRange;
    }

    /**
     * Whether the viewer perceives {@code other}, which has no cell: a wall that has one goes with it. A
     * wall with none is perceived whenever its position is in range: it hides what is behind it, never itself.
     */
    public boolean perceives(Entity other) {
        if (other.cell() != null || other.position() == null) {
            return false;
        }
        return other.polygon() == null ? sight.perceives(other)
                : other.position().distanceTo(sight.viewer().position()) <= range;
    }

    /**
     * Whether it perceives {@code cell}, one in range: it sees it, or it is a wall between it and one of
     * {@code perceived}.
     */
    public boolean perceives(Cell cell, Collection<Entity> perceived) {
        return sight.perceives(cell) || cell.kind() == Cell.Kind.WALL
                && perceived.stream().anyMatch(other -> sight.between(cell, other));
    }
}
