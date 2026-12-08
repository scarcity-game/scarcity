package com.pessimisticit.scarcity.pathfinding;

import com.pessimisticit.scarcity.world.model.Position;
import com.pessimisticit.scarcity.world.model.Shape;
import java.util.ArrayList;
import java.util.List;

/**
 * The candidate waypoints around one obstacle, for a mover that keeps {@code clearance} (its
 * radius plus a margin) from it: the corners of the obstacle grown by {@code clearance}. A path
 * around a convex obstacle bends only at these. {@link Pathfinder} drops those within the
 * clearance of another obstacle.
 */
final class Corners {
    private record DoublePair(double first, double second) {}

    /** A circle is grown into a regular polygon with this many corners, outside the grown circle. */
    static final int CIRCLE_CORNERS = 8;

    /** Below this (1 + cos of the turn at a corner), a corner is sharp and gets three points on an arc. */
    private static final double SHARP = 0.5;

    private Corners() {
    }

    static List<Position> of(Shape shape, double clearance) {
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
            corners.add(new Position(circle.position().x() + reach * Math.cos(angle), circle.position().y() + reach * Math.sin(angle)));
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
            DoublePair inPair = normal(vertices.get((i + size - 1) % size), vertex);
            DoublePair outPair = normal(vertex, vertices.get((i + 1) % size));
            double in0 = inPair.first();
            double in1 = inPair.second();
            double out0 = outPair.first();
            double out1 = outPair.second();
            double cos = in0 * out0 + in1 * out1;
            if (1.0 + cos >= SHARP) {
                double k = clearance / (1.0 + cos);
                corners.add(new Position(vertex.x() + k * (in0 + out0), vertex.y() + k * (in1 + out1)));
            } else {
                corners.addAll(arc(vertex, inPair, outPair, clearance));
            }
        }
        return corners;
    }

    private static List<Position> arc(Position vertex, DoublePair n1, DoublePair n2, double clearance) {
        double bx = n1.first() + n2.first();
        double by = n1.second() + n2.second();
        double len = Math.hypot(bx, by);
        DoublePair mid = len == 0.0 ? n1 : new DoublePair(bx / len, by / len);
        double half = Math.acos(Math.clamp(n1.first() * mid.first() + n1.second() * mid.second(), -1.0, 1.0));
        double reach = clearance / Math.cos(half / 2);
        List<Position> points = new ArrayList<>(3);
        for (DoublePair d : List.of(n1, mid, n2)) {
            points.add(new Position(vertex.x() + reach * d.first(), vertex.y() + reach * d.second()));
        }
        return points;
    }

    /** The outward unit normal of the edge {@code p1} to {@code p2} of a counter-clockwise polygon. */
    private static DoublePair normal(Position p1, Position p2) {
        double ex = p2.x() - p1.x();
        double ey = p2.y() - p1.y();
        double len = Math.hypot(ex, ey);
        return new DoublePair(ey / len, -ex / len);
    }
}
