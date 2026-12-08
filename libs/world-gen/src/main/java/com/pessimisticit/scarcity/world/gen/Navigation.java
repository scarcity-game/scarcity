package com.pessimisticit.scarcity.world.gen;

import com.pessimisticit.scarcity.world.model.Position;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.Deque;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Where a disc of a given clearance can go in a set of open cells, on any {@link CellGraph}
 * (#312): the <em>navigable</em> cells are the open ones whose centroid is at least {@code need}
 * from every wall, and two adjacent navigable cells are joined when the straight line between
 * their centroids is at least {@code need} from every wall too. A disc whose radius is
 * {@code need} (the passer's, with room to spare) can follow any chain of joined cells, so cells
 * in one region are all reachable by it. The walls are those {@link CellGraph#walls} would make.
 */
final class Navigation {

    private final CellGraph graph;
    private final BitSet open;
    private final double need;
    private final double[] clearance;
    private final PolygonGrid walls;

    Navigation(CellGraph graph, BitSet open, double need) {
        this.graph = graph;
        this.open = open;
        this.need = need;
        this.walls = Clearance.walls(graph, open);
        this.clearance = Clearance.of(graph, open, walls);
    }

    /** How far the cell's centroid is from the nearest wall; infinite for rock. */
    double clearance(int cell) {
        return clearance[cell];
    }

    boolean navigable(int cell) {
        return open.get(cell) && clearance[cell] >= need;
    }

    /** The groups of navigable cells joined to each other, each a set of cells, the biggest first. */
    List<BitSet> regions() {
        List<BitSet> regions = new ArrayList<>();
        BitSet seen = new BitSet(graph.size());
        for (int c = 0; c < graph.size(); c++) {
            if (navigable(c) && !seen.get(c)) {
                BitSet region = region(c);
                seen.or(region);
                regions.add(region);
            }
        }
        regions.sort((regionA, regionB) -> Integer.compare(regionB.cardinality(), regionA.cardinality()));
        return regions;
    }

    private BitSet region(int start) {
        BitSet seen = new BitSet(graph.size());
        Deque<Integer> queue = new ArrayDeque<>();
        seen.set(start);
        queue.add(start);
        while (!queue.isEmpty()) {
            int cell = queue.poll();
            for (int n : graph.neighbours(cell)) {
                if (!seen.get(n) && navigable(n) && joined(cell, n)) {
                    seen.set(n);
                    queue.add(n);
                }
            }
        }
        return seen;
    }

    /**
     * Whether the line between the centroids of two adjacent cells is at least {@code need} from
     * every wall. Only walls whose boxes come within {@code need} of the line's box can be nearer.
     */
    boolean joined(int fromCell, int toCell) {
        Position from = graph.centroid(fromCell);
        Position to = graph.centroid(toCell);
        final AtomicBoolean near = new AtomicBoolean(false);
        walls.near(Math.min(from.x(), to.x()), Math.min(from.y(), to.y()), Math.max(from.x(), to.x()),
                Math.max(from.y(), to.y()), need, wallIndex -> { if (!near.get()) { near.set(distance(from, to, walls.polygon(wallIndex)) < need); } });
        return !near.get();
    }

    /** From the segment {@code from}-{@code to} to a convex polygon outside it. */
    private static double distance(Position from, Position to, List<Position> polygon) {
        double best = Double.POSITIVE_INFINITY;
        for (int i = 0; i < polygon.size(); i++) {
            Position vertexA = polygon.get(i);
            Position vertexB = polygon.get((i + 1) % polygon.size());
            if (crosses(from, to, vertexA, vertexB)) {
                return 0.0;
            }
            best = Math.min(best, Math.min(Math.min(Clearance.toSegment(from, vertexA, vertexB), Clearance.toSegment(to, vertexA, vertexB)),
                    Math.min(Clearance.toSegment(vertexA, from, to), Clearance.toSegment(vertexB, from, to))));
        }
        return best;
    }

    private static boolean crosses(Position from, Position to, Position p0, Position p1) {
        double d1 = cross(from, to, p0);
        double d2 = cross(from, to, p1);
        double d3 = cross(p0, p1, from);
        double d4 = cross(p0, p1, to);
        return ((d1 > 0) != (d2 > 0)) && ((d3 > 0) != (d4 > 0));
    }

    private static double cross(Position p0, Position p1, Position p2) {
        return (p1.x() - p0.x()) * (p2.y() - p0.y()) - (p1.y() - p0.y()) * (p2.x() - p0.x());
    }
}
