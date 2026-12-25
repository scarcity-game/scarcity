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
        Segment way = new Segment(from, to);
        final AtomicBoolean near = new AtomicBoolean(false);
        walls.near(Math.min(from.x(), to.x()), Math.min(from.y(), to.y()), Math.max(from.x(), to.x()),
                Math.max(from.y(), to.y()), need, wallIndex -> { if (!near.get()) { near.set(way.distanceTo(walls.polygon(wallIndex)) < need); } });
        return !near.get();
    }
}
