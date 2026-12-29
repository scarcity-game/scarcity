package com.pessimisticit.scarcity.world.gen;

import com.pessimisticit.scarcity.world.model.Position;
import java.util.BitSet;
import java.util.Comparator;
import java.util.List;
import java.util.SplittableRandom;
import java.util.random.RandomGenerator;
import java.util.stream.IntStream;

/**
 * An area drawn by hand instead of generated: a map of characters, each a square of {@code side} and the first row the
 * north, laid under a tessellation. A cell is what the map has at its middle, {@code rock} or open. The tessellation's
 * own choices are always the same, so the same map makes the same walls and cells, but for the cells' ids.
 */
public final class DrawnMap {

    private static final long SEED = 1642;

    private final List<String> rows;
    private final double side;
    private final CellGraph graph;
    private final BitSet open;

    public DrawnMap(List<String> rows, char rock, Tessellation tessellation, double side) {
        this.rows = List.copyOf(rows);
        this.side = side;
        this.graph = tessellation.make(width(), height(), side, new Chance(new SplittableRandom(SEED)));
        this.open = new BitSet(graph.size());
        for (int cell = 0; cell < graph.size(); cell++) {
            open.set(cell, !graph.onBorder(cell) && at(graph.centroid(cell)) != rock);
        }
    }

    public double width() {
        return side * rows.getFirst().length();
    }

    public double height() {
        return side * rows.size();
    }

    private char at(Position position) {
        int row = Math.clamp((int) Math.floor((height() - position.y()) / side), 0, rows.size() - 1);
        int column = Math.clamp((int) Math.floor(position.x() / side), 0, rows.getFirst().length() - 1);
        return rows.get(row).charAt(column);
    }

    /** The middles of the open cells nearest to each {@code mark}, by rows from the north. */
    public List<Position> marked(char mark) {
        return marks(mark).stream().map(graph::centroid).toList();
    }

    private List<Integer> marks(char mark) {
        String all = String.join("", rows);
        int columns = rows.getFirst().length();
        return IntStream.range(0, all.length()).filter(place -> all.charAt(place) == mark)
                .mapToObj(place -> nearest(new Position(side * (place % columns + 0.5),
                        height() - side * (place / columns + 0.5)))).toList();
    }

    private int nearest(Position position) {
        return open.stream().boxed()
                .min(Comparator.comparingDouble(cell -> graph.centroid(cell).distanceTo(position))).orElseThrow();
    }

    /** Its walls and cells, the cells' ids from {@code rng}, with stairs up at each {@code up} and none down. */
    public Layout layout(char up, RandomGenerator rng) {
        return new Plan(open, marks(up), List.of(), List.of()).layout(graph, new Chance(rng));
    }
}
