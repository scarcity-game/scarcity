package com.pessimisticit.scarcity.world.gen;

import java.util.BitSet;
import java.util.List;
import java.util.Map;

/**
 * One open room filling its outline (the arena's): every cell but the border's is floor, so the walls
 * are one ring of cells round it. It draws nothing. The stairs and spawns go on the biggest region a
 * disc of radius {@code need} can reach ({@link Navigation}): the stairs up on its cell farthest from every
 * wall (the first such, in cell order), the stairs down on its cell most steps from that, and every other
 * cell of it is a spawn.
 */
public final class OpenGenerator implements Generator {

    @Override
    public String type() {
        return "open";
    }

    /** Only {@code clearance}: the room a disc needs, which a room with no rock in it always has. */
    @Override
    public Map<String, Object> params(double need) {
        return Params.start().put("clearance", need).toMap();
    }

    /**
     * The room: every cell not on {@code graph}'s border is open.
     *
     * @throws IllegalStateException if the disc's biggest region has fewer than two cells
     */
    @Override
    public Plan generate(CellGraph graph, Chance chance, double need) {
        BitSet open = new BitSet(graph.size());
        for (int c = 0; c < graph.size(); c++) {
            if (!graph.onBorder(c)) {
                open.set(c);
            }
        }
        Navigation navigation = new Navigation(graph, open, need);
        List<BitSet> regions = navigation.regions();
        List<Integer> roomy = regions.isEmpty() ? List.of() : regions.getFirst().stream().boxed().toList();
        if (roomy.size() < 2) {
            throw new IllegalStateException("open: room for a disc of radius " + need + " on " + roomy.size()
                    + " joined cells, two are needed");
        }
        int up = roomy.stream().reduce(roomy.getFirst(),
                (best, cell) -> navigation.clearance(cell) > navigation.clearance(best) ? cell : best);
        int[] steps = new OpenCells(graph, open).steps(up);
        int down = roomy.stream().reduce(up, (best, cell) -> steps[cell] > steps[best] ? cell : best);
        List<Integer> spawns = roomy.stream().filter(cell -> cell != up && cell != down).toList();
        return new Plan(open, up, down, spawns);
    }
}
