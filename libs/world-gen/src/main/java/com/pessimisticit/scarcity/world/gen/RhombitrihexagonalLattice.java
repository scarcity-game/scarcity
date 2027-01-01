package com.pessimisticit.scarcity.world.gen;

import com.pessimisticit.scarcity.world.model.Position;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The rhombitrihexagonal tiling, 3.4.6.4 (#1753): regular hexagons, squares and triangles of one edge {@code side},
 * each vertex with a triangle, a square, a hexagon and a square round it. The hexagons' centres are on the lattice of
 * {@code A = (d, 0)} and {@code B = (d / 2, √3 d / 2)}, {@code d = (√3 + 1) side}, from an origin, drawn or given,
 * their corners at 30 degrees and every 60 from there; a square joins two neighbouring hexagons and a triangle three.
 *
 * <p>Every vertex is a corner of exactly one hexagon: that hexagon and the corner's number are its key. A position is
 * computed once per key, so cells that meet hold equal {@link Position}s and the tiling is edge to edge with no
 * T-junction. Each cell is clipped to the box with {@link BoxClip}.
 */
final class RhombitrihexagonalLattice {

    private static final double ROOT3 = Math.sqrt(3.0);
    /** The steps in (A, B) to a hexagon's six neighbours, neighbour {@code n} at {@code 60 n} degrees. */
    private static final int[][] NEIGHBOURS = {{1, 0}, {0, 1}, {-1, 1}, {-1, 0}, {0, -1}, {1, -1}};

    private final double width;
    private final double height;
    private final double side;
    /** The distance between neighbouring hexagons' centres. */
    private final double apart;
    private final double originX;
    private final double originY;
    private final BoxClip boxClip;
    private final Map<Corner, Position> vertices;
    private final List<List<Position>> cells;

    /** Corner {@code k}, at {@code 30 + 60 k} degrees, of the hexagon at {@code i A + j B}. */
    private record Corner(int i, int j, int k) {
    }

    /** The lattice over the box, its origin drawn within one period. */
    RhombitrihexagonalLattice(double width, double height, double side, Chance chance) {
        this(width, height, side, drawnOrigin((ROOT3 + 1) * side, chance));
    }

    private static Position drawnOrigin(double apart, Chance chance) {
        return new Position(chance.uniform(0.0, apart), chance.uniform(0.0, ROOT3 * apart));
    }

    /** The lattice over the box with a hexagon centred on {@code origin}. */
    RhombitrihexagonalLattice(double width, double height, double side, Position origin) {
        if (!(width > 0.0) || !(height > 0.0) || !(side > 0.0)) {
            throw new IllegalArgumentException("rhombitrihexagonal lattice: need a positive box and side");
        }
        this.width = width;
        this.height = height;
        this.side = side;
        this.apart = (ROOT3 + 1) * side;
        this.boxClip = new BoxClip(width, height);
        this.vertices = new HashMap<>();
        this.cells = new ArrayList<>();
        this.originX = origin.x();
        this.originY = origin.y();
    }

    /** The hexagons, squares and triangles that reach into the box, clipped to it. */
    List<List<Position>> cells() {
        // A hexagon's squares and triangles reach less than two periods from its centre.
        double reach = 2 * apart;
        double row = ROOT3 * apart / 2;
        int last = (int) Math.ceil((height + reach - originY) / row);
        for (int j = (int) Math.floor((-reach - originY) / row); j <= last; j++) {
            double start = originX + j * apart / 2;
            int end = (int) Math.ceil((width + reach - start) / apart);
            for (int i = (int) Math.floor((-reach - start) / apart); i <= end; i++) {
                around(i, j);
            }
        }
        return cells;
    }

    /** One period's cells: the hexagon, the squares to three of its neighbours and the triangles on two corners. */
    private void around(int i, int j) {
        List<Position> hexagon = new ArrayList<>(6);
        for (int k = 0; k < 6; k++) {
            hexagon.add(vertex(i, j, k));
        }
        add(hexagon);
        for (int way = 0; way < 3; way++) {
            add(List.of(vertex(i, j, (way + 5) % 6), neighbourVertex(i, j, way, (way + 3) % 6),
                    neighbourVertex(i, j, way, (way + 2) % 6), vertex(i, j, way)));
        }
        for (int k = 0; k < 2; k++) {
            add(List.of(vertex(i, j, k), neighbourVertex(i, j, k, k + 2), neighbourVertex(i, j, k + 1, k + 4)));
        }
    }

    private void add(List<Position> polygon) {
        List<Position> piece = boxClip.clip(polygon);
        if (piece != null) {
            cells.add(piece);
        }
    }

    private Position neighbourVertex(int i, int j, int way, int k) {
        return vertex(i + NEIGHBOURS[way][0], j + NEIGHBOURS[way][1], k % 6);
    }

    private Position vertex(int i, int j, int k) {
        return vertices.computeIfAbsent(new Corner(i, j, k), corner -> new Position(
                originX + i * apart + j * apart / 2, originY + j * ROOT3 * apart / 2)
                .toward(Math.PI / 6 + corner.k() * Math.PI / 3, side));
    }
}
