package com.pessimisticit.scarcity.world.gen;

import com.pessimisticit.scarcity.world.model.Position;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.BitSet;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Makes the open cells one {@link Navigation} region (#312), so the largest passer can get from
 * any wide part of the cave to any other. While there are two regions, the smaller is joined to
 * the nearest other by the shortest way through the cells (never a border cell), and that way is
 * <em>widened</em>: its cells and every cell touching them are opened, so the passage is wider
 * than the passer needs wherever it was one cell wide. A region that can't be joined, because
 * rock on the border is in the way, is filled in; so is one that comes back as it was after its
 * way was widened, as where thin cells (Penrose rhombs) pinch the way below the passer's room:
 * widening it again would open nothing new, and filling in what it opened would undo it.
 */
final class Passages {

    /** The fewest rounds tried; a level of more cells than that gets as many rounds as cells (#371). */
    private static final int ROUNDS = 100;

    private final CellGraph graph;
    private final BitSet open;
    private final Map<Position, List<Integer>> cellsAt;
    private final Set<BitSet> widened;
    /** The regions left apart rather than filled in, when only some regions are joined. */
    private final Set<BitSet> apart;
    private final boolean fill;

    private Passages(CellGraph graph, BitSet open, boolean fill) {
        this.graph = graph;
        this.open = open;
        this.fill = fill;
        this.cellsAt = new HashMap<>();
        this.widened = new HashSet<>();
        this.apart = new HashSet<>();
        for (int c = 0; c < graph.size(); c++) {
            for (Position v : graph.polygon(c)) {
                cellsAt.computeIfAbsent(v, _ -> new ArrayList<>()).add(c);
            }
        }
    }

    /**
     * Joins the regions of the open cells that are at least {@code need} from every wall.
     *
     * @return the biggest region
     * @throws IllegalStateException if no cell has room
     */
    static BitSet widen(CellGraph graph, BitSet open, double need) {
        return widen(graph, open, need, null);
    }

    /**
     * As {@link #widen(CellGraph, BitSet, double)}, but only the regions holding a cell of
     * {@code anchors} are joined (all of them when it is null); the others are left as they are,
     * open, out of the disc's reach. A maze's nooks (#422) are such regions: joining each would
     * open the walls round it. With anchors, a region that can't be joined is left apart too, not
     * filled in: in a maze, filling a chamber would cut off every chamber beyond it.
     *
     * @return the biggest region holding an anchor
     */
    static BitSet widen(CellGraph graph, BitSet open, double need, BitSet anchors) {
        Passages passages = new Passages(graph, open, anchors == null);
        // Each round joins one region to another or fills it in, so there are never more rounds than cells.
        int rounds = Math.max(ROUNDS, graph.size());
        for (int round = 0; round < rounds; round++) {
            List<BitSet> regions = new Navigation(graph, open, need).regions().stream()
                    .filter(region -> anchors == null || region.intersects(anchors) && !passages.apart.contains(region)).toList();
            if (regions.isEmpty()) {
                throw new IllegalStateException("passages: no cell is " + need + " m from every wall");
            }
            if (regions.size() == 1) {
                return regions.getFirst();
            }
            passages.join(regions.getLast(), regions);
        }
        throw new IllegalStateException("passages: still apart after " + rounds + " rounds");
    }

    /**
     * Opens a wide way from {@code region} to the nearest cell of any other region. If that opens
     * nothing (rock on the border is in the way, which stays), or this region's way was widened
     * before and it is still apart, the region is filled in instead, with whatever open cells
     * that cuts off from the biggest region.
     */
    private void join(BitSet region, List<BitSet> regions) {
        int before = open.cardinality();
        if (widened.add((BitSet) region.clone())) {
            openWayFrom(region, regions);
        }
        if (open.cardinality() == before && !fill) {
            apart.add(region);
        } else if (open.cardinality() == before) {
            open.andNot(region);
            open.and(Connectivity.reachable(graph, open, regions.getFirst().nextSetBit(0)));
        }
    }

    private void openWayFrom(BitSet region, List<BitSet> regions) {
        BitSet others = new BitSet(graph.size());
        regions.stream().filter(other -> other != region).forEach(others::or);
        int[] parent = new int[graph.size()];
        Arrays.fill(parent, -2);
        Deque<Integer> queue = new ArrayDeque<>();
        region.stream().forEach(source -> {
            parent[source] = -1;
            queue.add(source);
        });
        while (!queue.isEmpty()) {
            int cell = queue.poll();
            for (int n : graph.neighbours(cell)) {
                if (parent[n] == -2 && !graph.onBorder(n)) {
                    parent[n] = cell;
                    if (others.get(n)) {
                        widenAlong(parent, n);
                        return;
                    }
                    queue.add(n);
                }
            }
        }
    }

    /** Opens the cells from {@code end} back to the start of the search, and every cell that touches one. */
    private void widenAlong(int[] parent, int end) {
        for (int c = end; c != -1; c = parent[c]) {
            for (Position v : graph.polygon(c)) {
                cellsAt.get(v).stream().filter(neighbour -> !graph.onBorder(neighbour)).forEach(open::set);
            }
        }
    }
}
