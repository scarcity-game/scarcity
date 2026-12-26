package com.pessimisticit.scarcity.world.gen;

import com.pessimisticit.scarcity.world.model.Position;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The rhombs of a {@link PenroseGraph}, drawn and cut to the box, before they are a graph. Its
 * lines and vertices are the state {@link PenroseGraph} needs while the rhombs are made, so they
 * are made here, first, and the graph is built from the result.
 */
final class PenroseTiling {

    private static final int FAMILIES = 5;

    private final double width;
    private final double height;
    private final double edge;
    private final double[] ex;
    private final double[] ey;
    private final double[] offset;
    private final BoxClip boxClip;
    private final Map<List<Integer>, Position> vertices;

    PenroseTiling(double width, double height, double edge, Chance chance) {
        if (!(width > 0.0) || !(height > 0.0) || !(edge > 0.0)) {
            throw new IllegalArgumentException("penrose: need a positive box and edge");
        }
        this.width = width;
        this.height = height;
        this.edge = edge;
        this.boxClip = new BoxClip(width, height);
        this.ex = new double[FAMILIES];
        this.ey = new double[FAMILIES];
        this.offset = new double[FAMILIES];
        this.vertices = new HashMap<>();
        double sum = 0.0;
        for (int j = 0; j < FAMILIES - 1; j++) {
            offset[j] = chance.uniform(0.0, 1.0);
            sum += offset[j];
        }
        offset[FAMILIES - 1] = -sum;
        double rotation = chance.uniform(0.0, 2 * Math.PI / FAMILIES);
        for (int j = 0; j < FAMILIES; j++) {
            ex[j] = Math.cos(rotation + 2 * Math.PI * j / FAMILIES);
            ey[j] = Math.sin(rotation + 2 * Math.PI * j / FAMILIES);
        }
    }

    double width() {
        return width;
    }

    double height() {
        return height;
    }

    double edge() {
        return edge;
    }

    /** Every rhomb that reaches into the box, clipped to it, by family pair and line. */
    List<List<Position>> rhombs() {
        // A vertex lies near 2.5 * edge * x for the grid point x it comes from (Σ e_j e_j^T = 2.5 I).
        double reach = Math.hypot(width, height) / 2 / (2.5 * edge) + 2.0;
        List<List<Position>> cells = new ArrayList<>();
        for (int r = 0; r < FAMILIES; r++) {
            for (int s = r + 1; s < FAMILIES; s++) {
                crossings(r, s, reach, cells);
            }
        }
        return cells;
    }

    /** Adds the rhomb of every crossing of a line of family {@code familyR} with one of family {@code familyS}. */
    private void crossings(int familyR, int familyS, double reach, List<List<Position>> cells) {
        for (int kr = lowest(familyR, reach); kr <= highest(familyR, reach); kr++) {
            for (int ks = lowest(familyS, reach); ks <= highest(familyS, reach); ks++) {
                List<Position> piece = boxClip.clip(rhomb(familyR, familyS, kr, ks));
                if (piece != null) {
                    cells.add(piece);
                }
            }
        }
    }

    private int lowest(int j, double reach) {
        return (int) Math.floor(-reach - offset[j]) - 1;
    }

    private int highest(int j, double reach) {
        return (int) Math.ceil(reach - offset[j]) + 1;
    }

    /**
     * The rhomb where line {@code kr} of family {@code familyR} crosses line {@code ks} of family {@code familyS},
     * counter-clockwise.
     */
    private List<Position> rhomb(int familyR, int familyS, int kr, int ks) {
        double det = ex[familyR] * ey[familyS] - ey[familyR] * ex[familyS];
        double br = kr + offset[familyR];
        double bs = ks + offset[familyS];
        double x = (br * ey[familyS] - ey[familyR] * bs) / det;
        double y = (ex[familyR] * bs - br * ex[familyS]) / det;
        int[] k = new int[FAMILIES];
        for (int j = 0; j < FAMILIES; j++) {
            k[j] = (int) Math.ceil(x * ex[j] + y * ey[j] - offset[j]);
        }
        List<Position> rhomb = new ArrayList<>(4);
        int[][] corners = {{kr, ks}, {kr + 1, ks}, {kr + 1, ks + 1}, {kr, ks + 1}};
        for (int[] c : corners) {
            k[familyR] = c[0];
            k[familyS] = c[1];
            rhomb.add(vertex(k));
        }
        // From (kr, ks) the sides run along e_r then e_s: counter-clockwise when e_s is left of e_r.
        return det > 0 ? rhomb : rhomb.reversed();
    }

    private Position vertex(int[] k) {
        return vertices.computeIfAbsent(Arrays.stream(k).boxed().toList(), key -> {
            double x = width / 2;
            double y = height / 2;
            for (int j = 0; j < FAMILIES; j++) {
                x += edge * key.get(j) * ex[j];
                y += edge * key.get(j) * ey[j];
            }
            return new Position(x, y);
        });
    }
}
