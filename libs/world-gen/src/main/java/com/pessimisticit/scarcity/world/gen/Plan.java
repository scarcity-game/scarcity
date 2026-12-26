package com.pessimisticit.scarcity.world.gen;

import com.pessimisticit.scarcity.world.model.Cell;
import com.pessimisticit.scarcity.world.model.Position;
import java.util.BitSet;
import java.util.List;

/**
 * What a {@link Generator} makes of a {@link CellGraph}: the open cells, the cells the stairs up
 * and down go on, and the cells a mouse may start on.
 */
public record Plan(BitSet open, int up, int down, List<Integer> spawns) {

    public Plan {
        open = (BitSet) open.clone();
        spawns = List.copyOf(spawns);
    }

    @Override
    public BitSet open() {
        return (BitSet) open.clone();
    }

    /** The layout of this plan on {@code graph}, the graph it was made on: walls, cells, stairs and spawns. */
    Layout layout(CellGraph graph, Chance chance) {
        List<Position> spawnPoints = spawns.stream().map(graph::centroid).toList();
        BitSet floor = open();
        List<List<Position>> openCells = floor.stream().mapToObj(graph::polygon).toList();
        List<Cell> cells = new OpenCells(graph, floor).cells(chance);
        return new Layout(graph.walls(floor), cells, graph.outer(cells), openCells, graph.centroid(up),
                graph.centroid(down), spawnPoints);
    }
}
