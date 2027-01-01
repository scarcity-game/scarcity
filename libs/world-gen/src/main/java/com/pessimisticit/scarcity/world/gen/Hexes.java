package com.pessimisticit.scarcity.world.gen;

import com.pessimisticit.scarcity.world.model.Position;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.IntStream;

/**
 * The hexagons of a rhombitrihexagonal tiling of edge {@code edge} with one at {@code anchor}
 * ({@link RhombitrihexagonalLattice}), by their places in its lattice: hexagon {@code (i, j)} is at
 * {@code anchor + i A + j B}.
 *
 * <p>A cell's centroid says which hexagons it belongs to: a hexagon to itself, a square to the two it joins and a
 * triangle to the three round it.
 */
public record Hexes(Position anchor, double edge) {

    private static final double ROOT3 = Math.sqrt(3.0);
    /** How far from a cell's centroid its hexagons' centres are at most, in edges: a triangle's are 1.58 away. */
    private static final double OWN = 1.7;

    /** One hexagon's place. */
    public record Hex(int i, int j) {

        /** How many hexagons it is from the anchor's. */
        public int ring() {
            return (Math.abs(i) + Math.abs(j) + Math.abs(i + j)) / 2;
        }

        /** The six hexagons beside it, each joined to it by a square. */
        public List<Hex> neighbours() {
            return List.of(new Hex(i + 1, j), new Hex(i, j + 1), new Hex(i - 1, j + 1), new Hex(i - 1, j),
                    new Hex(i, j - 1), new Hex(i + 1, j - 1));
        }
    }

    /** The distance between neighbouring hexagons' centres. */
    public double apart() {
        return (ROOT3 + 1) * edge;
    }

    /** The middle of {@code hex}. */
    public Position centre(Hex hex) {
        return new Position(anchor.x() + apart() * (hex.i() + hex.j() / 2.0),
                anchor.y() + apart() * hex.j() * ROOT3 / 2);
    }

    /** The hexagons the cell of centroid {@code position} belongs to. */
    List<Hex> of(Position position) {
        int row = (int) Math.round((position.y() - anchor.y()) / (apart() * ROOT3 / 2));
        List<Hex> own = new ArrayList<>(3);
        for (int j = row - 1; j <= row + 1; j++) {
            int column = (int) Math.round((position.x() - anchor.x()) / apart() - j / 2.0);
            for (int i = column - 1; i <= column + 1; i++) {
                Hex hex = new Hex(i, j);
                if (centre(hex).distanceTo(position) < OWN * edge) {
                    own.add(hex);
                }
            }
        }
        return own;
    }

    /** The hexagons whose centres are inside {@code patch} and {@code clear} metres from its edge, row by row. */
    List<Hex> inside(Patch patch, double clear) {
        double reach = patch.corners().stream().mapToDouble(anchor::distanceTo).max().orElseThrow();
        int most = (int) Math.ceil(2 * reach / apart());
        return IntStream.rangeClosed(-most, most).boxed()
                .flatMap(row -> IntStream.rangeClosed(-2 * most, 2 * most).mapToObj(column -> new Hex(column, row)))
                .filter(hex -> patch.covers(centre(hex)) && patch.distance(centre(hex)) >= clear - Patch.ON_LINE * 1e6)
                .toList();
    }
}
