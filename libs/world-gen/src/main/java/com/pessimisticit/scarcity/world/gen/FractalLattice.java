package com.pessimisticit.scarcity.world.gen;

import com.pessimisticit.scarcity.world.model.Position;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The fractalizing truncated trihexagonal tiling ({@link FractalMotif}) laid over the box (#596):
 * the period's tiles repeated on the lattice, each of edge {@code edge}, from an origin drawn within
 * one period ({@code name.origin.x}, {@code .y}: x over {@code PERIOD} edges and y over
 * {@code PERIOD √3 / 2}, a rectangle that holds each offset of the lattice once), and clipped to the
 * box with {@link BoxClip}.
 *
 * <p>Every corner is a {@link Cyclotomic} key and its position is computed once per key, so tiles
 * that meet hold equal {@link Position}s and the tiling is edge to edge with no T-junction.
 */
final class FractalLattice {

    private static final double ROOT3 = Math.sqrt(3.0);
    /** A tile reaches this far (in edges) beyond its centre cell's corners: a dodecagon's radius, rounded up. */
    private static final double REACH = 2.0;

    private final double width;
    private final double height;
    private final double edge;
    private final double originX;
    private final double originY;
    private final Map<Cyclotomic, Position> vertices;

    /** The lattice over the box, its origin drawn: {@code name.origin.x} and {@code .y}, within one period. */
    FractalLattice(double width, double height, double edge, String name, Recorder recorder) {
        if (!(width > 0.0) || !(height > 0.0) || !(edge > 0.0)) {
            throw new IllegalArgumentException(name + ": need a positive box and edge");
        }
        this.width = width;
        this.height = height;
        this.edge = edge;
        this.vertices = new HashMap<>();
        this.originX = recorder.uniform(name + ".origin.x", 0.0, FractalMotif.PERIOD * edge);
        this.originY = recorder.uniform(name + ".origin.y", 0.0, FractalMotif.PERIOD * ROOT3 / 2 * edge);
    }

    /** The tiles that reach into the box, clipped to it. */
    List<List<Position>> cells() {
        List<List<Position>> cells = new ArrayList<>();
        double period = FractalMotif.PERIOD;
        double rowHeight = period * ROOT3 / 2;
        // The box in edges from the lattice's origin; a tile's centre is within a period and a half of its translation.
        double left = -originX / edge;
        double right = (width - originX) / edge;
        double bottom = -originY / edge;
        double top = (height - originY) / edge;
        int rowFrom = (int) Math.floor((bottom - REACH) / rowHeight) - 1;
        int rowTo = (int) Math.ceil((top + REACH) / rowHeight);
        for (int row = rowFrom; row <= rowTo; row++) {
            int from = (int) Math.floor((left - 1.5 * period - REACH) / period - row / 2.0);
            int to = (int) Math.ceil((right + REACH) / period - row / 2.0);
            for (int col = from; col <= to; col++) {
                addPeriod(cells, FractalMotif.lattice(col, row));
            }
        }
        return cells;
    }

    private void addPeriod(List<List<Position>> cells, Cyclotomic shift) {
        for (List<Cyclotomic> tile : FractalMotif.tiles()) {
            List<Position> polygon = new ArrayList<>(tile.size());
            for (Cyclotomic corner : tile) {
                polygon.add(vertex(corner.plus(shift)));
            }
            List<Position> piece = BoxClip.toBox(polygon, width, height);
            if (piece != null) {
                cells.add(piece);
            }
        }
    }

    private Position vertex(Cyclotomic key) {
        return vertices.computeIfAbsent(key,
                k -> new Position(originX + edge * k.x(), originY + edge * k.y()));
    }
}
