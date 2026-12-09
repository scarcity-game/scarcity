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
            Position a = polygon.get(i);
            Position b = polygon.get((i + 1) % polygon.size());
            twice += a.x() * b.y() - b.x() * a.y();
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
            Position a = vertices.get(i);
            Position b = vertices.get((i + 1) % vertices.size());
            double ex = b.x() - a.x();
            double ey = b.y() - a.y();
            double s = Math.clamp(((point.x() - a.x()) * ex + (point.y() - a.y()) * ey) / (ex * ex + ey * ey), 0.0, 1.0);
            nearest = Math.min(nearest, Math.hypot(point.x() - a.x() - s * ex, point.y() - a.y() - s * ey));
        }
        return nearest;
    }
}
