package com.pessimisticit.scarcity.world.gen;

import com.pessimisticit.scarcity.world.model.Position;
import java.util.List;

/** The straight line from one point to another, such as a cell's edge or the way between two centroids. */
record Segment(Position from, Position to) {

    double distanceTo(Position point) {
        return Clearance.toSegment(point, from, to);
    }

    /** The distance to a convex polygon neither end is in: 0 if the line crosses it. */
    double distanceTo(List<Position> polygon) {
        double best = Double.POSITIVE_INFINITY;
        for (int i = 0; i < polygon.size(); i++) {
            Segment edge = new Segment(polygon.get(i), polygon.get((i + 1) % polygon.size()));
            if (crosses(edge)) {
                return 0.0;
            }
            best = Math.min(best, Math.min(Math.min(edge.distanceTo(from), edge.distanceTo(to)),
                    Math.min(distanceTo(edge.from), distanceTo(edge.to))));
        }
        return best;
    }

    boolean crosses(Segment other) {
        double d1 = side(other.from);
        double d2 = side(other.to);
        double d3 = other.side(from);
        double d4 = other.side(to);
        return ((d1 > 0) != (d2 > 0)) && ((d3 > 0) != (d4 > 0));
    }

    /** Positive to the left of the line, negative to its right. */
    private double side(Position point) {
        return (to.x() - from.x()) * (point.y() - from.y()) - (to.y() - from.y()) * (point.x() - from.x());
    }
}
