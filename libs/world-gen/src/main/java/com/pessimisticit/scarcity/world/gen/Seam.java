package com.pessimisticit.scarcity.world.gen;

import com.pessimisticit.scarcity.world.model.Position;
import com.pessimisticit.scarcity.world.model.Segment;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.NavigableSet;
import java.util.TreeSet;

/**
 * One tiling inside another (#1699): the outer tiling's cells lose the {@link Patch}, the inner one's are clipped to
 * it, and every point where either meets the line between them becomes a vertex of the cells on both sides.
 *
 * <p>Before the cut each tiling's vertices near the line move onto it ({@link Nudge}), and after it the small cells
 * still left there are joined to their neighbours ({@link Mending}), so that no tiny cells line the seam.
 *
 * <p>Every edge of a piece knows the line it lies on, a tiling's edge or a patch edge's, so a crossing is computed
 * from those two lines alone and every cell that has it gets the identical {@link Position}. Splitting leaves edges
 * with other cells' vertices on them; each edge then takes in the vertices of its line that lie between its ends.
 */
final class Seam {

    private static final int INSIDE = 1;
    private static final int OUTSIDE = -1;

    private final Patch patch;
    private final double cellSide;
    /** The patch's edges, edge {@code i} from corner {@code i}. */
    private final List<Line> sides;

    /** The seam round {@code patch} between tilings of cells of mean area {@code cellSide²}. */
    Seam(Patch patch, double cellSide) {
        this.patch = patch;
        this.cellSide = cellSide;
        this.sides = new ArrayList<>();
        int corners = patch.corners().size();
        for (int i = 0; i < corners; i++) {
            sides.add(new Line(new Segment(corner(i), corner((i + 1) % corners)), i));
        }
    }

    /** A line an edge lies along: patch edge number {@code side}, or a tiling's edge ({@code side} -1). */
    private record Line(Segment segment, int side) {
    }

    /** A piece's vertex and the line of its edge to the next one. */
    private record Vertex(Position at, Line line) {
    }

    /**
     * {@code outer}'s cells outside the patch and {@code inner}'s inside it, in the box of {@code outer}.
     *
     * @throws IllegalArgumentException if the patch isn't strictly inside both tilings' boxes
     */
    CellGraph inlay(CellGraph outer, CellGraph inner) {
        requireInside(outer.bounds());
        requireInside(inner.bounds());
        Nudge nudge = new Nudge(patch, cellSide);
        List<List<Position>> around = nudge.onto(outer, List.of());
        List<Position> meeting = around.stream().flatMap(List::stream).filter(patch::onEdge).distinct().toList();
        List<List<Vertex>> pieces = new ArrayList<>();
        for (List<Position> cell : around) {
            cutOut(vertices(cell), pieces);
        }
        int outside = pieces.size();
        for (List<Position> cell : nudge.onto(inner, meeting)) {
            keepInside(vertices(cell), pieces);
        }
        Mending mending = new Mending(patch, cellSide, new Patchwork(joined(pieces), outer.bounds()), outside);
        return new PolygonGraph(mending.mend(), outer.bounds().get(0), outer.bounds().get(1));
    }

    private void requireInside(List<Position> bounds) {
        Position lower = bounds.get(0);
        Position upper = bounds.get(1);
        boolean inside = patch.corners().stream().allMatch(corner -> corner.x() > lower.x() && corner.x() < upper.x()
                && corner.y() > lower.y() && corner.y() < upper.y());
        if (!inside) {
            throw new IllegalArgumentException("patch: " + patch.corners() + " is not strictly inside the box "
                    + lower + " to " + upper);
        }
    }

    private static List<Vertex> vertices(List<Position> polygon) {
        List<Vertex> vertices = new ArrayList<>(polygon.size());
        for (int i = 0; i < polygon.size(); i++) {
            Segment edge = new Segment(polygon.get(i), polygon.get((i + 1) % polygon.size()));
            vertices.add(new Vertex(edge.from(), new Line(edge.undirected(), -1)));
        }
        return vertices;
    }

    /**
     * Adds what is outside the patch of {@code cell}: piece {@code i} is outside patch edge {@code i} and inside the
     * edges before it, so every piece is convex. A cell the patch takes nothing of is added as it is.
     */
    private void cutOut(List<Vertex> cell, List<List<Vertex>> pieces) {
        List<List<Vertex>> outside = new ArrayList<>();
        List<Vertex> rest = cell;
        for (int side = 0; side < sides.size() && !flat(rest); side++) {
            List<Vertex> piece = clip(rest, side, OUTSIDE);
            if (!flat(piece)) {
                outside.add(piece);
            }
            rest = clip(rest, side, INSIDE);
        }
        if (flat(rest)) {
            pieces.add(cell);
        } else {
            pieces.addAll(outside);
        }
    }

    private void keepInside(List<Vertex> cell, List<List<Vertex>> pieces) {
        List<Vertex> rest = cell;
        for (int side = 0; side < sides.size() && !flat(rest); side++) {
            rest = clip(rest, side, INSIDE);
        }
        if (!flat(rest)) {
            pieces.add(rest);
        }
    }

    private boolean flat(List<Vertex> piece) {
        return patch.flat(piece.stream().map(Vertex::at).toList());
    }

    /** The part of the convex {@code piece} on the {@code keep} side of patch edge {@code side}'s line, or on it. */
    private List<Vertex> clip(List<Vertex> piece, int side, int keep) {
        Line cut = sides.get(side);
        List<Vertex> clipped = new ArrayList<>(piece.size() + 2);
        for (int i = 0; i < piece.size(); i++) {
            Vertex from = piece.get(i);
            int fromSide = keep * sideOf(from.at(), cut);
            int toSide = keep * sideOf(piece.get((i + 1) % piece.size()).at(), cut);
            if (fromSide >= 0 && toSide >= 0) {
                clipped.add(from);
            } else if (fromSide == 0) {
                clipped.add(new Vertex(from.at(), cut));
            } else if (fromSide > 0) {
                clipped.add(from);
                clipped.add(new Vertex(crossing(from.line(), cut), cut));
            } else if (toSide > 0) {
                clipped.add(new Vertex(crossing(from.line(), cut), from.line()));
            }
        }
        return distinct(clipped);
    }

    /** Without the vertices equal to the next one, whose edges have no length. */
    private static List<Vertex> distinct(List<Vertex> piece) {
        List<Vertex> distinct = new ArrayList<>(piece.size());
        for (int i = 0; i < piece.size(); i++) {
            if (!piece.get(i).at().equals(piece.get((i + 1) % piece.size()).at())) {
                distinct.add(piece.get(i));
            }
        }
        return distinct;
    }

    /** +1 left of the line (inside the patch's edge), -1 right of it, 0 on it. */
    private static int sideOf(Position position, Line line) {
        double off = off(position, line);
        if (Math.abs(off) <= Patch.ON_LINE) {
            return 0;
        }
        return off > 0.0 ? INSIDE : OUTSIDE;
    }

    private static boolean on(Position position, Line line) {
        return sideOf(position, line) == 0;
    }

    /** How far left of the line the position is, in metres. */
    private static double off(Position position, Line line) {
        Segment segment = line.segment();
        return segment.from().cross(segment.to(), position) / segment.length();
    }

    /**
     * Where {@code line} crosses patch edge {@code cut}'s line, the same from every cell: a patch corner is the corner
     * itself.
     */
    private Position crossing(Line line, Line cut) {
        if (line.side() >= 0) {
            return meeting(line.side(), cut.side());
        }
        Segment edge = line.segment();
        for (Position corner : List.of(cut.segment().from(), cut.segment().to())) {
            if (edge.distance(corner) <= Patch.ON_LINE) {
                return corner;
            }
        }
        return along(edge, cut);
    }

    /** Where the lines of two patch edges meet: at a corner when they are next to each other. */
    private Position meeting(int first, int second) {
        int low = Math.min(first, second);
        int high = Math.max(first, second);
        if (high - low == 1) {
            return corner(high);
        }
        if (low == 0 && high == patch.corners().size() - 1) {
            return corner(0);
        }
        return along(sides.get(low).segment(), sides.get(high));
    }

    /** The point of the line through {@code edge} that is on {@code cut}'s line. */
    private static Position along(Segment edge, Line cut) {
        double from = off(edge.from(), cut);
        return edge.along(from / (from - off(edge.to(), cut)));
    }

    private Position corner(int i) {
        return patch.corners().get(i);
    }

    /** The pieces' polygons, each edge with the other pieces' vertices on it taken in, in order. */
    private List<List<Position>> joined(List<List<Vertex>> pieces) {
        List<NavigableSet<Position>> onSides = sides.stream().map(line -> ordered(line.segment())).toList();
        Map<Segment, NavigableSet<Position>> onEdges = new HashMap<>();
        for (List<Vertex> piece : pieces) {
            collect(piece, onSides, onEdges);
        }
        List<List<Position>> polygons = new ArrayList<>(pieces.size());
        for (List<Vertex> piece : pieces) {
            List<Position> polygon = new ArrayList<>(piece.size());
            for (int i = 0; i < piece.size(); i++) {
                Vertex from = piece.get(i);
                Position to = piece.get((i + 1) % piece.size()).at();
                int side = sharedSide(from, to);
                NavigableSet<Position> line = side >= 0 ? onSides.get(side) : onEdges.get(from.line().segment());
                polygon.add(from.at());
                polygon.addAll(between(line, from.at(), to));
            }
            polygons.add(List.copyOf(polygon));
        }
        return polygons;
    }

    /** Files each vertex under the patch edges' lines it is on, and under the tiling's edges it ends a part of. */
    private void collect(List<Vertex> piece, List<NavigableSet<Position>> onSides,
            Map<Segment, NavigableSet<Position>> onEdges) {
        for (int i = 0; i < piece.size(); i++) {
            Vertex from = piece.get(i);
            for (int side = 0; side < sides.size(); side++) {
                if (on(from.at(), sides.get(side))) {
                    onSides.get(side).add(from.at());
                }
            }
            if (from.line().side() < 0) {
                NavigableSet<Position> edge = onEdges.computeIfAbsent(from.line().segment(), Seam::ordered);
                edge.add(from.at());
                edge.add(piece.get((i + 1) % piece.size()).at());
            }
        }
    }

    /** The patch edge whose line the edge from {@code from} to {@code to} lies on; -1 if it is a tiling's alone. */
    private int sharedSide(Vertex from, Position to) {
        for (int side = 0; side < sides.size(); side++) {
            if (on(from.at(), sides.get(side)) && on(to, sides.get(side))) {
                return side;
            }
        }
        return from.line().side();
    }

    /** An empty set of positions in the order they come along {@code segment}. */
    private static NavigableSet<Position> ordered(Segment segment) {
        double dx = segment.to().x() - segment.from().x();
        double dy = segment.to().y() - segment.from().y();
        return new TreeSet<>(Comparator.<Position>comparingDouble(position -> position.x() * dx + position.y() * dy)
                .thenComparingDouble(Position::x)
                .thenComparingDouble(Position::y));
    }

    /** The positions of {@code line} strictly between {@code from} and {@code to}, going from the one to the other. */
    private static NavigableSet<Position> between(NavigableSet<Position> line, Position from, Position to) {
        return line.comparator().compare(from, to) < 0
                ? line.subSet(from, false, to, false)
                : line.subSet(to, false, from, false).descendingSet();
    }
}
