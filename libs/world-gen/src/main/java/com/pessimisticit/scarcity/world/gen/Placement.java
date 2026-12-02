package com.pessimisticit.scarcity.world.gen;

import java.util.BitSet;
import java.util.List;

/**
 * Where the stairs and spawns of a level of open cells go, for the generators whose open space is
 * not rooms ({@link CaveGenerator}, {@link MazeGenerator}). The stairs go on cells of the region a
 * disc can reach whose centroid is more than {@link CaveGenerator#STAIRS_CLEAR} from every wall:
 * the up stairs on one drawn from those, the down stairs on the one farthest from it through open
 * cells. Spawns are the other open cells more than {@link CaveGenerator#SPAWN_CLEAR} from every
 * wall and {@link CaveGenerator#SPAWN_APART} from both stairs (in a small level where none is that
 * far from the stairs, the cells near them).
 */
final class Placement {

    private final CellGraph graph;
    private final BitSet open;
    private final double[] clearance;
    private final List<Integer> clear;

    /** The stairs' candidates in {@code region}, the cells a disc can reach among the {@code open} ones. */
    Placement(CellGraph graph, BitSet open, BitSet region) {
        this.graph = graph;
        this.open = open;
        this.clearance = Clearance.of(graph, open);
        this.clear = region.stream().filter(c -> clearance[c] > CaveGenerator.STAIRS_CLEAR).boxed().toList();
    }

    /** Whether there is room for both stairs: two cells clear enough. */
    boolean fits() {
        return clear.size() >= 2;
    }

    /** The plan, the up stairs drawn as {@code stairsUp} from the clear cells; {@link #fits} must hold. */
    Plan place(Recorder recorder, String stairsUp) {
        int up = clear.get(recorder.index(stairsUp, clear.size()));
        int[] steps = WorldGen.steps(graph, open, up);
        int down = clear.stream().reduce(up, (best, c) -> steps[c] > steps[best] ? c : best);
        // The stairs' own cells are 0 from themselves, so not far from them.
        List<Integer> spawns = open.stream().filter(c -> clearance[c] > CaveGenerator.SPAWN_CLEAR
                && far(c, up) && far(c, down)).boxed().toList();
        return new Plan(open, up, down, spawns.isEmpty() ? nearSpawns(up, down) : spawns);
    }

    /**
     * The spawns of a small level whose every clear cell is near the stairs: the clear cells but the stairs' own,
     * or failing those any open cell but theirs. They draw nothing, so a level with spawns far from the stairs
     * is made as before.
     */
    private List<Integer> nearSpawns(int up, int down) {
        List<Integer> others = open.stream().filter(c -> c != up && c != down).boxed().toList();
        List<Integer> clearOthers = others.stream().filter(c -> clearance[c] > CaveGenerator.SPAWN_CLEAR).toList();
        return clearOthers.isEmpty() ? others : clearOthers;
    }

    private boolean far(int cell, int stairs) {
        return graph.centroid(cell).distanceTo(graph.centroid(stairs)) >= CaveGenerator.SPAWN_APART;
    }
}
