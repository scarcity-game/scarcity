package com.pessimisticit.scarcity.world.model.mesh;

import com.pessimisticit.scarcity.world.model.Position;
import java.util.List;

/** Distances between points, segments and convex counter-clockwise polygons, in metres. */
public final class Plane {

    private Plane() {
    }

    /** Twice the signed area of a, b, c: positive when c is left of a to b. */
    public static double cross(Position a, Position b, Position c) {
        return (b.x() - a.x()) * (c.y() - a.y()) - (b.y() - a.y()) * (c.x() - a.x());
    }

    /** The centre of mass of a convex polygon's area. */
    public static Position centroid(List<Position> polygon) {
        Position origin = polygon.get(0);
        double twiceArea = 0.0;
        double cx = 0.0;
        double cy = 0.0;
        for (int i = 1; i < polygon.size() - 1; i++) {
            Position vertexA = polygon.get(i);
            Position vertexB = polygon.get(i + 1);
            double triangleCross = cross(origin, vertexA, vertexB);
            twiceArea += triangleCross;
            cx += triangleCross * (origin.x() + vertexA.x() + vertexB.x());
            cy += triangleCross * (origin.y() + vertexA.y() + vertexB.y());
        }
        return new Position(cx / (3.0 * twiceArea), cy / (3.0 * twiceArea));
    }

    /** The point a fraction {@code t} of the way from a to b. */
    static Position along(Position a, Position b, double t) {
        return new Position(a.x() + (b.x() - a.x()) * t, a.y() + (b.y() - a.y()) * t);
    }

    static double toSegment(Position p, Position vertexA, Position vertexB) {
        double ex = vertexB.x() - vertexA.x();
        double ey = vertexB.y() - vertexA.y();
        double len2 = ex * ex + ey * ey;
        double tParam = len2 == 0.0 ? 0.0 : Math.clamp(((p.x() - vertexA.x()) * ex + (p.y() - vertexA.y()) * ey) / len2, 0.0, 1.0);
        double dx = p.x() - (vertexA.x() + tParam * ex);
        double dy = p.y() - (vertexA.y() + tParam * ey);
        return Math.sqrt(dx * dx + dy * dy);
    }

    /** Whether {@code p} is inside the polygon or on its boundary. */
    static boolean inside(Position p, List<Position> polygon) {
        int polygonSize = polygon.size();
        for (int i = 0; i < polygonSize; i++) {
            if (cross(polygon.get(i), polygon.get((i + 1) % polygonSize), p) < 0.0) {
                return false;
            }
        }
        return true;
    }

    /** From {@code p} to the convex counter-clockwise polygon: 0 inside it. */
    public static double toPolygon(Position p, List<Position> polygon) {
        if (inside(p, polygon)) {
            return 0.0;
        }
        double best = Double.POSITIVE_INFINITY;
        int polygonSize = polygon.size();
        for (int i = 0; i < polygonSize; i++) {
            best = Math.min(best, toSegment(p, polygon.get(i), polygon.get((i + 1) % polygonSize)));
        }
        return best;
    }

    /** Whether the segments ab and cd meet, touching included. */
    static boolean meet(Position a, Position b, Position c, Position d) {
        double d1 = cross(c, d, a);
        double d2 = cross(c, d, b);
        double d3 = cross(a, b, c);
        double d4 = cross(a, b, d);
        if (straddles(d1, d2) && straddles(d3, d4)) {
            return true;
        }
        return touches(d1, a, c, d) || touches(d2, b, c, d) || touches(d3, c, a, b) || touches(d4, d, a, b);
    }

    private static boolean straddles(double u, double v) {
        return u > 0.0 && v < 0.0 || u < 0.0 && v > 0.0;
    }

    /** Whether {@code p}, {@code side} from the line ab, lies on the segment ab. */
    private static boolean touches(double side, Position p, Position a, Position b) {
        return side == 0.0 && toSegment(p, a, b) == 0.0;
    }

    /** Between the segments ab and cd: 0 when they meet. */
    static double segmentToSegment(Position a, Position b, Position c, Position d) {
        if (meet(a, b, c, d)) {
            return 0.0;
        }
        return Math.min(Math.min(toSegment(a, c, d), toSegment(b, c, d)),
                Math.min(toSegment(c, a, b), toSegment(d, a, b)));
    }

    /** From the segment ab to the polygon: 0 when it touches or enters it. */
    static double segmentToPolygon(Position a, Position b, List<Position> polygon) {
        if (inside(a, polygon) || inside(b, polygon)) {
            return 0.0;
        }
        double best = Double.POSITIVE_INFINITY;
        int polygonSize = polygon.size();
        for (int i = 0; i < polygonSize; i++) {
            best = Math.min(best, segmentToSegment(a, b, polygon.get(i), polygon.get((i + 1) % polygonSize)));
        }
        return best;
    }
}
