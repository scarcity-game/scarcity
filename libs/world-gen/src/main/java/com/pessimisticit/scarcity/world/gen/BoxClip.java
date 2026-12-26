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
record BoxClip(double width, double height) {

    /** The part of the convex {@code polygon} in the box; null if nothing of it with any area is. */
    List<Position> clip(List<Position> polygon) {
        List<Position> clipped = polygon;
        clipped = cut(clipped, BoxSide.LEFT, 0.0);
        clipped = cut(clipped, BoxSide.RIGHT, width);
        clipped = cut(clipped, BoxSide.BOTTOM, 0.0);
        clipped = cut(clipped, BoxSide.TOP, height);
        clipped = distinct(clipped);
        return clipped.size() >= 3 && area(clipped) > 0.0 ? clipped : null;
    }

    /** Keeps the part of {@code polygon} on the box's side of {@code boxSide}, which lies at {@code at}. */
    private static List<Position> cut(List<Position> polygon, BoxSide boxSide, double at) {
        List<Position> out = new ArrayList<>();
        for (int i = 0; i < polygon.size(); i++) {
            Position positionA = polygon.get(i);
            Position positionB = polygon.get((i + 1) % polygon.size());
            boolean aIn = boxSide.holds(positionA, at);
            boolean bIn = boxSide.holds(positionB, at);
            if (aIn) {
                out.add(positionA);
            }
            if (aIn != bIn) {
                out.add(boxSide.crossing(positionA, positionB, at));
            }
        }
        return out;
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
