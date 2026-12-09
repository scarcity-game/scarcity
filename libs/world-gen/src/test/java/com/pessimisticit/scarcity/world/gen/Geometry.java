package com.pessimisticit.scarcity.world.gen;

import com.pessimisticit.scarcity.world.model.Position;
import java.util.List;

/** Point and polygon geometry for the tests. */
final class Geometry {

    private Geometry() {
    }

    /** The area of the counter-clockwise polygon {@code p}: negative if it runs clockwise. */
    static double area(List<Position> p) {
        double twice = 0.0;
        for (int i = 0; i < p.size(); i++) {
            Position vertexA = p.get(i);
            Position vertexB = p.get((i + 1) % p.size());
            twice += vertexA.x() * vertexB.y() - vertexB.x() * vertexA.y();
        }
        return twice / 2;
    }

    /** From {@code p} to the convex, counter-clockwise polygon {@code v}: 0 inside it. */
    static double distance(Position p, List<Position> v) {
        if (WorldGenTest.inside(p, v)) {
            return 0.0;
        }
        double nearest = Double.POSITIVE_INFINITY;
        for (int i = 0; i < v.size(); i++) {
            Position vertexA = v.get(i);
            Position vertexB = v.get((i + 1) % v.size());
            double ex = vertexB.x() - vertexA.x();
            double ey = vertexB.y() - vertexA.y();
            double fraction = Math.clamp(((p.x() - vertexA.x()) * ex + (p.y() - vertexA.y()) * ey) / (ex * ex + ey * ey), 0.0, 1.0);
            nearest = Math.min(nearest, Math.hypot(p.x() - vertexA.x() - fraction * ex, p.y() - vertexA.y() - fraction * ey));
        }
        return nearest;
    }
}
