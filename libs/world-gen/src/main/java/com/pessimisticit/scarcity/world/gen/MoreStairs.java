package com.pessimisticit.scarcity.world.gen;

import com.pessimisticit.scarcity.world.model.Position;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.BitSet;
import java.util.List;

/**
 * The stairs of an area beyond the one up and one down its {@link Generator} placed (#1643), so that someone who finds
 * one watched has another way. Each goes on the cell farthest, along the open cells, from every stairs placed before
 * it, of those a disc can reach, with room for stairs and not {@link Plan#reserved}. Nothing is
 * drawn.
 */
final class MoreStairs {

    /** How far apart stairs are at least, in metres, a straight line between their middles. */
    static final double APART = 3.0;

    /** Rounding: a way exactly as wide as the disc lets it through. */
    private static final double TOLERANCE = 1e-9;

    private final CellGraph graph;
    private final Plan plan;
    private final OpenCells openCells;
    private final BitSet free;
    /** How many cells each cell is from the nearest stairs. */
    private final int[] steps;

    /** For a disc of radius {@code need}, on {@code graph}, the one {@code plan} was made on. */
    MoreStairs(CellGraph graph, Plan plan, double need) {
        this.graph = graph;
        this.plan = plan;
        this.openCells = new OpenCells(graph, plan.open());
        this.free = new BitSet(graph.size());
        this.steps = new int[graph.size()];
        Navigation navigation = new Navigation(graph, plan.open(), need - TOLERANCE);
        navigation.region(plan.up()).stream()
                .filter(cell -> navigation.clearance(cell) > CaveGenerator.STAIRS_CLEAR)
                .forEach(free::set);
        free.andNot(plan.reserved());
        Arrays.fill(steps, Integer.MAX_VALUE);
        take(plan.up());
        take(plan.down());
    }

    /** The plan with up to {@code ups} stairs up and {@code downs} down, one of each in turn while there is room. */
    Plan upTo(int ups, int downs) {
        List<Integer> up = new ArrayList<>(plan.ups());
        List<Integer> down = new ArrayList<>(plan.downs());
        while (!free.isEmpty() && (up.size() < ups || down.size() < downs)) {
            if (up.size() < ups) {
                up.add(next());
            }
            if (down.size() < downs && !free.isEmpty()) {
                down.add(next());
            }
        }
        return new Plan(plan.open(), up, down, spawns(up, down), plan.reserved());
    }

    /** The free cell farthest from every stairs so far, the first of them on a tie; taken. */
    private int next() {
        int farthest = free.stream().reduce((best, cell) -> steps[cell] > steps[best] ? cell : best).orElseThrow();
        take(farthest);
        return farthest;
    }

    private void take(int stairs) {
        int[] from = openCells.steps(stairs);
        for (int cell = 0; cell < steps.length; cell++) {
            if (from[cell] >= 0) {
                steps[cell] = Math.min(steps[cell], from[cell]);
            }
        }
        Position middle = graph.centroid(stairs);
        free.stream().filter(cell -> graph.centroid(cell).distanceTo(middle) < APART).forEach(free::clear);
    }

    /** The generator's spawns that are clear of the added stairs too; those off their cells when none is. */
    private List<Integer> spawns(List<Integer> ups, List<Integer> downs) {
        List<Integer> added = new ArrayList<>(ups.subList(1, ups.size()));
        added.addAll(downs.subList(1, downs.size()));
        List<Integer> clear = plan.spawns().stream().filter(spawn -> added.stream().allMatch(stairs ->
                graph.centroid(spawn).distanceTo(graph.centroid(stairs)) >= CaveGenerator.SPAWN_APART)).toList();
        return clear.isEmpty() ? plan.spawns().stream().filter(spawn -> !added.contains(spawn)).toList() : clear;
    }
}
