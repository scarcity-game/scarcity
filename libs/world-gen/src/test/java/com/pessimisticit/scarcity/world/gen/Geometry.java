package com.pessimisticit.scarcity.world.gen;

import com.pessimisticit.scarcity.world.model.Position;
import java.util.List;

/** Point and polygon geometry for the tests. */
final class Geometry {

    private Geometry() {
    }

    /** The area of the counter-clockwise polygon {@code polygon}: negative if it runs clockwise. */
    static double area(List<Position> polygon) {
        double twice = 0.0;
        for (int i = 0; i < polygon.size(); i++) {
            Position vertexA = polygon.get(i);
            Position vertexB = polygon.get((i + 1) % polygon.size());
            twice += vertexA.x() * vertexB.y() - vertexB.x() * vertexA.y();
        }
        return twice / 2;
    }

    /** From {@code point} to the convex, counter-clockwise polygon {@code vertices}: 0 inside it. */
    static double distance(Position point, List<Position> vertices) {
        if (WorldGenTest.inside(point, vertices)) {
            return 0.0;
        }
        double nearest = Double.POSITIVE_INFINITY;
        for (int i = 0; i < vertices.size(); i++) {
            Position vertexA = vertices.get(i);
            Position vertexB = vertices.get((i + 1) % vertices.size());
            double ex = vertexB.x() - vertexA.x();
            double ey = vertexB.y() - vertexA.y();
            double fraction = Math.clamp(
                    ((point.x() - vertexA.x()) * ex + (point.y() - vertexA.y()) * ey) / (ex * ex + ey * ey), 0.0, 1.0);
            nearest = Math.min(nearest,
                    Math.hypot(point.x() - vertexA.x() - fraction * ex, point.y() - vertexA.y() - fraction * ey));
        }
        return nearest;
    }
}
