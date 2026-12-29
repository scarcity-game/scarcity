package com.pessimisticit.scarcity.world.model.mesh;

import com.pessimisticit.scarcity.world.model.ConvexOutline;
import com.pessimisticit.scarcity.world.model.Position;
import com.pessimisticit.scarcity.world.model.Segment;
import java.util.ArrayList;
import java.util.List;

/**
 * A convex polygon cut by a line into the piece left of it and the piece right of it, and the
 * points where the line crosses an edge (each a new vertex of both pieces, and of the cell across
 * that edge). A vertex within {@link #ON_LINE} of the line is on it and goes to both pieces.
 *
 * @param left    the piece left of the line (from {@code from} toward {@code to}), counter-clockwise
 * @param right   the piece right of it
 * @param crossed the edges the line crosses between their ends, with the point where
 */
record Split(List<Position> left, List<Position> right, List<Crossing> crossed) {

    /** Metres from the line within which a vertex counts as on it. */
    static final double ON_LINE = 1e-9;
    /** The least area of a piece, in square metres. */
    static final double MIN_AREA = 0.01;
    /** The least thickness of a piece (twice its area over its perimeter), in metres. */
    static final double MIN_THICKNESS = 0.02;

    /** The line crosses {@code edge} at {@code at}. */
    record Crossing(Segment edge, Position at) {
    }

    /**
     * Cuts {@code polygon} by the line through {@code from} and {@code to}.
     *
     * @throws IllegalArgumentException if the line doesn't pass through the polygon's inside, or a
     *     piece would be smaller than {@link #MIN_AREA} or thinner than {@link #MIN_THICKNESS}
     */
    static Split of(List<Position> polygon, Position from, Position to) {
        double length = from.distanceTo(to);
        if (length == 0.0) {
            throw new IllegalArgumentException("line: needs two different points");
        }
        int polygonSize = polygon.size();
        double[] side = new double[polygonSize];
        for (int i = 0; i < polygonSize; i++) {
            double sideValue = from.cross(to, polygon.get(i)) / length;
            side[i] = Math.abs(sideValue) <= ON_LINE ? 0.0 : sideValue;
        }
        List<Position> left = new ArrayList<>();
        List<Position> right = new ArrayList<>();
        List<Crossing> crossed = new ArrayList<>();
        for (int i = 0; i < polygonSize; i++) {
            Segment edge = new ConvexOutline(polygon).edge(i);
            Position vertex = edge.from();
            if (side[i] >= 0.0) {
                left.add(vertex);
            }
            if (side[i] <= 0.0) {
                right.add(vertex);
            }
            int j = (i + 1) % polygonSize;
            if (side[i] * side[j] < 0.0) {
                Position at = edge.along(side[i] / (side[i] - side[j]));
                left.add(at);
                right.add(at);
                crossed.add(new Crossing(edge, at));
            }
        }
        require(left, "left");
        require(right, "right");
        return new Split(List.copyOf(left), List.copyOf(right), List.copyOf(crossed));
    }

    private static void require(List<Position> piece, String which) {
        ConvexOutline outline = new ConvexOutline(piece);
        double area = outline.area();
        if (piece.size() < 3 || area < MIN_AREA) {
            throw new IllegalArgumentException("line: the " + which + " piece would be " + area
                    + " m², under " + MIN_AREA + " (or the line misses the cell)");
        }
        double thickness = 2.0 * area / outline.perimeter();
        if (thickness < MIN_THICKNESS) {
            throw new IllegalArgumentException("line: the " + which + " piece would be " + thickness
                    + " m thick, under " + MIN_THICKNESS);
        }
    }

    /**
     * {@code polygon} (of the cell across a crossed edge, where the edge runs the other way) with {@code at} put into
     * that edge.
     */
    static List<Position> insert(List<Position> polygon, Crossing crossing) {
        List<Position> result = new ArrayList<>(polygon.size() + 1);
        Segment twin = crossing.edge().reversed();
        for (Segment edge : new ConvexOutline(polygon).edges()) {
            result.add(edge.from());
            if (edge.equals(twin)) {
                result.add(crossing.at());
            }
        }
        if (result.size() != polygon.size() + 1) {
            throw new IllegalStateException("polygon: has no edge " + twin.from() + " to " + twin.to());
        }
        return result;
    }
}
