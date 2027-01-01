package com.pessimisticit.scarcity.world.model;

import java.util.ArrayList;
import java.util.List;

/** The outline of a convex counter-clockwise polygon. It holds the list it is given, and doesn't check it. */
public record ConvexOutline(List<Position> vertices) {

    /** The enclosed area, in square metres: negative if the vertices go clockwise. */
    public double area() {
        double sum = 0.0;
        for (int i = 0; i < vertices.size(); i++) {
            Segment edge = edge(i);
            sum += edge.from().x() * edge.to().y() - edge.to().x() * edge.from().y();
        }
        return sum / 2.0;
    }

    public double perimeter() {
        double sum = 0.0;
        for (int i = 0; i < vertices.size(); i++) {
            sum += edge(i).length();
        }
        return sum;
    }

    /** The least distance between two parallel lines either side of the polygon. */
    public double width() {
        double width = Double.POSITIVE_INFINITY;
        for (int i = 0; i < vertices.size(); i++) {
            Segment edge = edge(i);
            double length = edge.length();
            double far = 0.0;
            for (Position vertex : vertices) {
                far = Math.max(far, Math.abs(edge.from().cross(edge.to(), vertex)) / length);
            }
            width = Math.min(width, far);
        }
        return width;
    }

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
        // The innermost loop of the mesh and of area generation: no Segment per edge.
        Position from = vertices.getLast();
        for (Position to : vertices) {
            if (from.cross(to, point) < 0.0) {
                return false;
            }
            from = to;
        }
        return true;
    }

    /** From {@code point} to the polygon: 0 inside it. */
    public double distance(Position point) {
        return covers(point) ? 0.0 : edgeDistance(point);
    }

    /** From {@code point}, inside the polygon or not, to its nearest edge. */
    public double edgeDistance(Position point) {
        double best = Double.POSITIVE_INFINITY;
        for (int i = 0; i < vertices.size(); i++) {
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
        for (int i = 0; i < vertices.size(); i++) {
            best = Math.min(best, segment.distance(edge(i)));
        }
        return best;
    }

    /** Whether {@code segment} comes nearer than {@code reach}: {@code distance(segment) < reach}, but sooner. */
    public boolean nearer(Segment segment, double reach) {
        if (covers(segment.from()) || covers(segment.to())) {
            return 0.0 < reach;
        }
        for (int i = 0; i < vertices.size(); i++) {
            if (segment.distance(edge(i)) < reach) {
                return true;
            }
        }
        return false;
    }

    /** The edge from vertex {@code i} to the next. */
    public Segment edge(int i) {
        return new Segment(vertices.get(i), vertices.get((i + 1) % vertices.size()));
    }

    /** Its edges in order, the first from the first vertex. */
    public List<Segment> edges() {
        List<Segment> edges = new ArrayList<>(vertices.size());
        for (int i = 0; i < vertices.size(); i++) {
            edges.add(edge(i));
        }
        return edges;
    }
}
