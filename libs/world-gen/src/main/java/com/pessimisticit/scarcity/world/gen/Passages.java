package com.pessimisticit.scarcity.world.gen;

import java.util.BitSet;
import java.util.HashSet;
import java.util.List;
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

    /** The fewest rounds tried; an area of more cells than that gets as many rounds as cells (#371). */
    private static final int ROUNDS = 100;

    private final CellGraph graph;
    private final BitSet open;
    private final Set<BitSet> widened;
    /** The regions left apart rather than filled in, when only some regions are joined. */
    private final Set<BitSet> apart;
    /** The cells whose regions are joined; null when every region is, and one that can't be is filled in. */
    private final BitSet anchors;

    private Passages(CellGraph graph, BitSet open, BitSet anchors) {
        this.graph = graph;
        this.open = open;
        this.anchors = anchors;
        this.widened = new HashSet<>();
        this.apart = new HashSet<>();
    }

    /** Joins every region of {@code open}. */
    static Passages joiningAll(CellGraph graph, BitSet open) {
        return new Passages(graph, open, null);
    }

    /** Joins the regions of {@code open} that hold a cell of {@code anchors}. */
    static Passages joiningAnchors(CellGraph graph, BitSet open, BitSet anchors) {
        return new Passages(graph, open, anchors);
    }

    /** {@link OpenCells#widen(double, BitSet)}. */
    BitSet join(double need) {
        // Each round joins one region to another or fills it in, so there are never more rounds than cells.
        int rounds = Math.max(ROUNDS, graph.size());
        Navigation navigation = null;
        for (int round = 0; round < rounds; round++) {
            navigation = navigation == null ? new Navigation(graph, open, need) : navigation.again();
            List<BitSet> regions = navigation.regions().stream()
                    .filter(region -> anchors == null || region.intersects(anchors) && !apart.contains(region))
                    .toList();
            if (regions.isEmpty()) {
                throw new IllegalStateException("passages: no cell is " + need + " m from every wall");
            }
            if (regions.size() == 1) {
                return regions.getFirst();
            }
            join(regions.getLast(), regions);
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
        if (open.cardinality() == before && anchors != null) {
            apart.add(region);
        } else if (open.cardinality() == before) {
            open.andNot(region);
            open.and(new OpenCells(graph, open).reachable(regions.getFirst().nextSetBit(0)));
        }
    }

    /** Opens the cells of the shortest way to another region, and every cell that touches one. */
    private void openWayFrom(BitSet region, List<BitSet> regions) {
        BitSet others = new BitSet(graph.size());
        regions.stream().filter(other -> other != region).forEach(others::or);
        new Wavefront(graph, region).shortestWayTo(others).ifPresent(way -> way.forEach(cell -> {
            open.set(cell);
            graph.touching(cell).stream().filter(neighbour -> !graph.onBorder(neighbour)).forEach(open::set);
        }));
    }
}
