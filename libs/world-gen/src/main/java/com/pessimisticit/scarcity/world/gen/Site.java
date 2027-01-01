package com.pessimisticit.scarcity.world.gen;

import java.util.BitSet;
import java.util.List;
import java.util.Map;

/**
 * A part of an area that is not left to the cave (#1699): what a {@link CaveGenerator} keeps open, keeps out of and
 * builds. No stairs and no spawns go on any of it.
 */
public interface Site {

    /**
     * Which cells of a graph it takes.
     *
     * @param kept    cells open from the start and after every smoothing round: the cave grows round them
     * @param reached groups of cells of {@code kept}: a cave where the passer can't get into every one is drawn again
     * @param whole   whether a cave in which any of {@code kept} is filled in again is drawn again too; else those
     *                are opened again when the stairs are placed
     * @param rock    cells the cave is made without: they are solid to it, and no way of it goes through them
     * @param floor   the cells of {@code rock} that are open floor in the finished area
     */
    record Parts(BitSet kept, List<BitSet> reached, boolean whole, BitSet rock, BitSet floor) {

        public Parts {
            reached = List.copyOf(reached);
        }

        /** No part of an area at all. */
        static Parts none() {
            return new Parts(new BitSet(), List.of(), true, new BitSet(), new BitSet());
        }
    }

    /**
     * The cells it takes of {@code graph}.
     *
     * @throws IllegalArgumentException if it holds no cell, or reaches the graph's edge, where rock stays
     */
    Parts parts(CellGraph graph);

    /** What an area's log says of it, after the generator's own parameters. */
    Map<String, Object> params();
}
