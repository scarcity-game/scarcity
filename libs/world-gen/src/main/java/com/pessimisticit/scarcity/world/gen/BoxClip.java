package com.pessimisticit.scarcity.world.gen;

import com.pessimisticit.scarcity.world.model.Position;
import java.util.ArrayList;
import java.util.List;

/**
 * Sutherland-Hodgman clipping of a convex polygon to the box [0, width] by [0, height], for
 * tessellations whose cells cross it. Where an edge shared by two cells crosses a side, both cells
 * compute the crossing from the edge's lexicographically lower end, so they get the identical
 * point, and a point on a side has that side's coordinate exactly. A piece is dropped only when it
 * has no area at all: a sliver of any width is kept, else its neighbours would have an edge with no
 * cell across it (#427).
 */
final class BoxClip {

    private BoxClip() {
    }

    /** The part of the convex {@code polygon} in [0, width] by [0, height]; null if nothing of it with any area is. */
    static List<Position> toBox(List<Position> polygon, double width, double height) {
        List<Position> clipped = polygon;
        clipped = side(clipped, 0, 0.0, true);
        clipped = side(clipped, 0, width, false);
        clipped = side(clipped, 1, 0.0, true);
        clipped = side(clipped, 1, height, false);
        clipped = distinct(clipped);
        return clipped.size() >= 3 && area(clipped) > 0.0 ? clipped : null;
    }

    /** Keeps the part where coordinate {@code axis} is at least (or, if not {@code above}, at most) {@code at}. */
    private static List<Position> side(List<Position> polygon, int axis, double at, boolean above) {
        List<Position> out = new ArrayList<>();
        for (int i = 0; i < polygon.size(); i++) {
            Position positionA = polygon.get(i);
            Position positionB = polygon.get((i + 1) % polygon.size());
            boolean aIn = inside(positionA, axis, at, above);
            boolean bIn = inside(positionB, axis, at, above);
            if (aIn) {
                out.add(positionA);
            }
            if (aIn != bIn) {
                out.add(crossing(positionA, positionB, axis, at));
            }
        }
        return out;
    }

    private static boolean inside(Position position, int axis, double at, boolean above) {
        double coord = axis == 0 ? position.x() : position.y();
        return above ? coord >= at : coord <= at;
    }

    /** Where the segment crosses the line, from its lower end (by x, then y), the line's coordinate exact. */
    private static Position crossing(Position positionA, Position positionB, int axis, double at) {
        boolean aFirst = positionA.x() < positionB.x() || positionA.x() == positionB.x() && positionA.y() < positionB.y();
        Position from = aFirst ? positionA : positionB;
        Position to = aFirst ? positionB : positionA;
        if (axis == 0) {
            double fraction = (at - from.x()) / (to.x() - from.x());
            return new Position(at, from.y() + fraction * (to.y() - from.y()));
        }
        double fraction = (at - from.y()) / (to.y() - from.y());
        return new Position(from.x() + fraction * (to.x() - from.x()), at);
    }

    private static double area(List<Position> polygon) {
        double twice = 0.0;
        for (int i = 0; i < polygon.size(); i++) {
            Position positionA = polygon.get(i);
            Position positionB = polygon.get((i + 1) % polygon.size());
            twice += positionA.x() * positionB.y() - positionB.x() * positionA.y();
        }
        return twice / 2;
    }

    private static List<Position> distinct(List<Position> polygon) {
        List<Position> out = new ArrayList<>();
        for (Position p : polygon) {
            if (out.isEmpty() || !out.getLast().equals(p)) {
                out.add(p);
            }
        }
        while (out.size() > 1 && out.getFirst().equals(out.getLast())) {
            out.removeLast();
        }
        return out;
    }
}
