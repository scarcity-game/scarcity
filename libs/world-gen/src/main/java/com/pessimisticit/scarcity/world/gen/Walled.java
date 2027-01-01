package com.pessimisticit.scarcity.world.gen;

import com.pessimisticit.scarcity.world.model.Position;
import java.util.BitSet;
import java.util.List;

/**
 * A graph with the cells in {@code rock} counted as border cells: a generator leaves them solid and digs no way through
 * them.
 */
record Walled(CellGraph graph, BitSet rock) implements CellGraph {

    @Override
    public int size() {
        return graph.size();
    }

    @Override
    public List<Position> polygon(int cell) {
        return graph.polygon(cell);
    }

    @Override
    public Position centroid(int cell) {
        return graph.centroid(cell);
    }

    @Override
    public List<Integer> neighbours(int cell) {
        return graph.neighbours(cell);
    }

    @Override
    public List<Integer> touching(int cell) {
        return graph.touching(cell);
    }

    @Override
    public boolean onBorder(int cell) {
        return rock.get(cell) || graph.onBorder(cell);
    }

    @Override
    public double minEdge() {
        return graph.minEdge();
    }

    @Override
    public List<Position> bounds() {
        return graph.bounds();
    }
}
