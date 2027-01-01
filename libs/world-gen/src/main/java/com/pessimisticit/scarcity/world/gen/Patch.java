package com.pessimisticit.scarcity.world.gen;

import com.pessimisticit.scarcity.world.model.ConvexOutline;
import com.pessimisticit.scarcity.world.model.Position;
import com.pessimisticit.scarcity.world.model.Segment;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

/**
 * A convex part of an area set apart (#1699): another tiling inside it ({@link Tessellation.Inlaid}), and, as the
 * {@link Site} of a {@link CaveGenerator}, open floor.
 *
 * @param corners its corners in area coordinates, counter-clockwise, no three in a line
 */
public record Patch(List<Position> corners) implements Site {

    /** Metres from an edge's line within which a point is on it: more than rounding, less than any shape. */
    static final double ON_LINE = 1e-12;

    public Patch {
        corners = List.copyOf(corners);
        if (corners.size() < 3) {
            throw new IllegalArgumentException("patch: needs 3 or more corners, got " + corners.size());
        }
        for (int edge = 0; edge < corners.size(); edge++) {
            Position from = corners.get(edge);
            Position to = corners.get((edge + 1) % corners.size());
            for (Position corner : corners) {
                if (!corner.equals(from) && !corner.equals(to) && !(from.cross(to, corner) > 0.0)) {
                    throw new IllegalArgumentException("patch: must be convex and counter-clockwise, no three corners "
                            + "in a line; " + corner + " is not left of " + from + " to " + to);
                }
            }
        }
    }

    /** The regular polygon of {@code sides} corners on the circle round {@code centre}, the first at {@code angle}. */
    public static Patch regular(Position centre, double radius, int sides, double angle) {
        List<Position> corners = new ArrayList<>(sides);
        for (int i = 0; i < sides; i++) {
            corners.add(centre.toward(angle + 2 * Math.PI * i / sides, radius));
        }
        return new Patch(corners);
    }

    /** Whether {@code position} is inside the patch or on its edge. */
    public boolean covers(Position position) {
        return new ConvexOutline(corners).covers(position);
    }

    /** The edge from corner {@code i} to the next. */
    Segment edge(int i) {
        return new ConvexOutline(corners).edge(i);
    }

    /** The edge nearest {@code position}. */
    Segment nearestEdge(Position position) {
        return new ConvexOutline(corners).edges().stream()
                .min(Comparator.comparingDouble(edge -> edge.distance(position))).orElseThrow();
    }

    /** How far {@code position} is from the patch's edge, inside the patch or not. */
    double distance(Position position) {
        return new ConvexOutline(corners).edgeDistance(position);
    }

    /** Whether {@code position} is on the patch's edge. */
    boolean onEdge(Position position) {
        return distance(position) <= ON_LINE;
    }

    /** Whether both are on one edge. */
    boolean along(Position first, Position second) {
        for (int i = 0; i < corners.size(); i++) {
            if (edge(i).distance(first) <= ON_LINE && edge(i).distance(second) <= ON_LINE) {
                return true;
            }
        }
        return false;
    }

    /** Whether the polygon has no area: fewer than 3 vertices, or all on one edge's line. */
    boolean flat(List<Position> polygon) {
        if (polygon.size() < 3) {
            return true;
        }
        for (int i = 0; i < corners.size(); i++) {
            Segment edge = edge(i);
            if (polygon.stream().allMatch(vertex -> Math.abs(edge.from().cross(edge.to(), vertex))
                    <= ON_LINE * edge.length())) {
                return true;
            }
        }
        return false;
    }

    /** Open floor all over, and the cave grows round it. */
    @Override
    public Parts parts(CellGraph graph) {
        BitSet cells = cells(graph);
        return new Parts(cells, List.of(cells), true, new BitSet(), new BitSet());
    }

    @Override
    public Map<String, Object> params() {
        return Map.of("patch", corners);
    }

    /**
     * The cells of {@code graph} whose centroid it covers.
     *
     * @throws IllegalArgumentException if there is none, or one is on the graph's edge: the patch reaches the area's
     *     outline, where rock stays
     */
    BitSet cells(CellGraph graph) {
        BitSet cells = new BitSet(graph.size());
        for (int cell = 0; cell < graph.size(); cell++) {
            if (covers(graph.centroid(cell))) {
                if (graph.onBorder(cell)) {
                    throw new IllegalArgumentException("patch: " + corners + " reaches the edge of the area");
                }
                cells.set(cell);
            }
        }
        if (cells.isEmpty()) {
            throw new IllegalArgumentException("patch: no cell of the area is in " + corners);
        }
        return cells;
    }
}
