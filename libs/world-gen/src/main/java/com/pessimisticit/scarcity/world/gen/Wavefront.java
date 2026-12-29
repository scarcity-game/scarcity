package com.pessimisticit.scarcity.world.gen;

import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.BitSet;
import java.util.Deque;
import java.util.LinkedList;
import java.util.List;
import java.util.Optional;

/** A search from every cell of {@code sources} at once, through any cell but those on the border. */
record Wavefront(CellGraph graph, BitSet sources) {

    /** In place of the cell another was reached from: not reached yet, or a source itself. */
    private static final int UNSEEN = -2;
    private static final int SOURCE = -1;

    /** The fewest cells from a source to one of {@code targets}, both included; empty when the border is in the way. */
    Optional<List<Integer>> shortestWayTo(BitSet targets) {
        int[] parent = new int[graph.size()];
        Arrays.fill(parent, UNSEEN);
        Deque<Integer> queue = new ArrayDeque<>();
        sources.stream().forEach(source -> {
            parent[source] = SOURCE;
            queue.add(source);
        });
        while (!queue.isEmpty()) {
            int cell = queue.poll();
            for (int next : graph.neighbours(cell)) {
                if (parent[next] != UNSEEN || graph.onBorder(next)) {
                    continue;
                }
                parent[next] = cell;
                if (targets.get(next)) {
                    return Optional.of(way(parent, next));
                }
                queue.add(next);
            }
        }
        return Optional.empty();
    }

    private static List<Integer> way(int[] parent, int end) {
        LinkedList<Integer> way = new LinkedList<>();
        for (int cell = end; cell != SOURCE; cell = parent[cell]) {
            way.addFirst(cell);
        }
        return way;
    }
}
