package com.pessimisticit.scarcity.pathfinding;

import com.pessimisticit.scarcity.world.model.Position;
import com.pessimisticit.scarcity.world.model.Shape;
import com.pessimisticit.scarcity.world.model.Vector;
import java.util.ArrayList;
import java.util.List;

/**
 * The candidate waypoints around one obstacle, for a mover that keeps {@code clearance} (its
 * radius plus a margin) from it: the corners of the obstacle grown by {@code clearance}. A path
 * around a convex obstacle bends only at these. {@link Pathfinder} drops those within the
 * clearance of another obstacle.
 */
record Corners(Shape shape) {

    /** A circle is grown into a regular polygon with this many corners, outside the grown circle. */
    static final int CIRCLE_CORNERS = 8;

    /** Below this (1 + cos of the turn at a corner), a corner is sharp and gets three points on an arc. */
    private static final double SHARP = 0.5;

    /** The waypoints around the shape at {@code clearance} from it. */
    List<Position> around(double clearance) {
        return switch (shape) {
            case Shape.Circle circle -> circle(circle, clearance);
            case Shape.Polygon polygon -> polygon(polygon.vertices(), clearance);
        };
    }

    private static List<Position> circle(Shape.Circle circle, double clearance) {
        double reach = (circle.radius() + clearance) / Math.cos(Math.PI / CIRCLE_CORNERS);
        List<Position> corners = new ArrayList<>(CIRCLE_CORNERS);
        for (int k = 0; k < CIRCLE_CORNERS; k++) {
            double angle = 2 * Math.PI * k / CIRCLE_CORNERS;
            corners.add(circle.position().toward(angle, reach));
        }
        return corners;
    }

    /**
     * Each vertex of the counter-clockwise polygon moved out to where its two edges, each moved
     * out by {@code clearance}, meet. A sharp vertex, where that point would be far out, gets
     * three points on an arc around it instead.
     */
    private static List<Position> polygon(List<Position> vertices, double clearance) {
        int size = vertices.size();
        List<Position> corners = new ArrayList<>(size);
        for (int i = 0; i < size; i++) {
            Position vertex = vertices.get(i);
            Vector in = normal(vertices.get((i + size - 1) % size), vertex);
            Vector out = normal(vertex, vertices.get((i + 1) % size));
            double cos = in.dot(out);
            if (1.0 + cos >= SHARP) {
                double k = clearance / (1.0 + cos);
                corners.add(vertex.plus(in.plus(out), k));
            } else {
                corners.addAll(arc(vertex, in, out, clearance));
            }
        }
        return corners;
    }

    /**
     * Points at {@code n1}, the bisector and {@code n2} from {@code vertex}, far enough out that the chords between
     * them clear it.
     */
    private static List<Position> arc(Position vertex, Vector n1, Vector n2, double clearance) {
        Vector between = n1.plus(n2);
        Vector mid = between.isZero() ? n1 : between.over(between.length());
        double half = Math.acos(Math.clamp(n1.dot(mid), -1.0, 1.0));
        double reach = clearance / Math.cos(half / 2);
        List<Position> points = new ArrayList<>(3);
        for (Vector normal : List.of(n1, mid, n2)) {
            points.add(vertex.plus(normal, reach));
        }
        return points;
    }

    /** The outward unit normal of the edge {@code p1} to {@code p2} of a counter-clockwise polygon. */
    private static Vector normal(Position p1, Position p2) {
        double ex = p2.x() - p1.x();
        double ey = p2.y() - p1.y();
        double len = Math.hypot(ex, ey);
        return new Vector(ey / len, -ex / len);
    }
}
