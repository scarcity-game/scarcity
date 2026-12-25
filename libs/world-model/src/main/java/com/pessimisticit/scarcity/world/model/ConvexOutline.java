package com.pessimisticit.scarcity.world.model;

import java.util.List;

/** The outline of a convex counter-clockwise polygon. It holds the list it is given, and doesn't check it. */
public record ConvexOutline(List<Position> vertices) {

    /** The centre of mass of the polygon's area. */
    public Position centroid() {
        Position origin = vertices.get(0);
        double twiceArea = 0.0;
        double cx = 0.0;
        double cy = 0.0;
        for (int i = 1; i < vertices.size() - 1; i++) {
            Position vertexA = vertices.get(i);
            Position vertexB = vertices.get(i + 1);
            double triangleCross = origin.cross(vertexA, vertexB);
            twiceArea += triangleCross;
            cx += triangleCross * (origin.x() + vertexA.x() + vertexB.x());
            cy += triangleCross * (origin.y() + vertexA.y() + vertexB.y());
        }
        return new Position(cx / (3.0 * twiceArea), cy / (3.0 * twiceArea));
    }

    /** Whether {@code point} is inside the polygon or on its boundary. */
    public boolean covers(Position point) {
        int size = vertices.size();
        for (int i = 0; i < size; i++) {
            if (vertices.get(i).cross(vertices.get((i + 1) % size), point) < 0.0) {
                return false;
            }
        }
        return true;
    }

    /** From {@code point} to the polygon: 0 inside it. */
    public double distance(Position point) {
        if (covers(point)) {
            return 0.0;
        }
        double best = Double.POSITIVE_INFINITY;
        int size = vertices.size();
        for (int i = 0; i < size; i++) {
            best = Math.min(best, edge(i).distance(point));
        }
        return best;
    }

    /** From {@code segment} to the polygon: 0 when it touches or enters it. */
    public double distance(Segment segment) {
        if (covers(segment.from()) || covers(segment.to())) {
            return 0.0;
        }
        double best = Double.POSITIVE_INFINITY;
        int size = vertices.size();
        for (int i = 0; i < size; i++) {
            best = Math.min(best, segment.distance(edge(i)));
        }
        return best;
    }

    /** The edge from vertex {@code i} to the next. */
    public Segment edge(int i) {
        return new Segment(vertices.get(i), vertices.get((i + 1) % vertices.size()));
    }
}
