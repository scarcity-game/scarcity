package com.pessimisticit.scarcity.world.seed;

import com.pessimisticit.scarcity.world.model.Cell;
import com.pessimisticit.scarcity.world.model.Position;

/** A cell with the radius of the disc round its centroid that holds it: to pass over those too far off quickly. */
record Bounded(Cell cell, double radius) {

    static Bounded of(Cell cell) {
        return new Bounded(cell, cell.polygon().stream().mapToDouble(cell.position()::distanceTo).max().orElseThrow());
    }

    /** Whether any of it may be within {@code reach} of {@code point}. */
    boolean within(Position point, double reach) {
        return cell.position().distanceTo(point) <= reach + radius;
    }
}
