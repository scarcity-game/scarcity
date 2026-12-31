package com.pessimisticit.scarcity.world.gen;

import com.pessimisticit.scarcity.world.model.Cell;
import com.pessimisticit.scarcity.world.model.Position;
import java.util.BitSet;
import java.util.List;

/**
 * What a {@link Generator} makes of a {@link CellGraph}: the open cells, the cells the stairs up
 * and down go on (at least one of each), the cells a mouse may start on, and those {@code reserved}, where no
 * stairs are added.
 */
public record Plan(BitSet open, List<Integer> ups, List<Integer> downs, List<Integer> spawns, BitSet reserved) {

    public Plan {
        open = (BitSet) open.clone();
        ups = List.copyOf(ups);
        downs = List.copyOf(downs);
        spawns = List.copyOf(spawns);
        reserved = (BitSet) reserved.clone();
    }

    /** A plan with nothing reserved. */
    public Plan(BitSet open, List<Integer> ups, List<Integer> downs, List<Integer> spawns) {
        this(open, ups, downs, spawns, new BitSet());
    }

    /** A plan with one stairs up and one down, as a generator makes it. */
    public Plan(BitSet open, int up, int down, List<Integer> spawns) {
        this(open, List.of(up), List.of(down), spawns);
    }

    /** The first stairs up's cell. */
    public int up() {
        return ups.getFirst();
    }

    /** The first stairs down's cell. */
    public int down() {
        return downs.getFirst();
    }

    @Override
    public BitSet open() {
        return (BitSet) open.clone();
    }

    @Override
    public BitSet reserved() {
        return (BitSet) reserved.clone();
    }

    /** This plan with {@code cells} reserved. */
    Plan reserving(BitSet cells) {
        return new Plan(open, ups, downs, spawns, cells);
    }

    /** The layout of this plan on {@code graph}, the graph it was made on: walls, cells, stairs and spawns. */
    Layout layout(CellGraph graph, Chance chance) {
        List<Position> spawnPoints = spawns.stream().map(graph::centroid).toList();
        BitSet floor = open();
        List<List<Position>> openCells = floor.stream().mapToObj(graph::polygon).toList();
        List<Cell> cells = new OpenCells(graph, floor).cells(chance);
        return new Layout(graph.walls(floor), cells, graph.outer(cells), openCells,
                ups.stream().map(graph::centroid).toList(), downs.stream().map(graph::centroid).toList(), spawnPoints);
    }
}
