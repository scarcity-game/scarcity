package com.pessimisticit.scarcity.world.gen;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The tiles of one period of the fractalizing truncated trihexagonal tiling (#596): edge to edge
 * regular triangles, squares, hexagons and dodecagons of one edge, every edge at a multiple of 30
 * degrees, periodic on the triangular lattice of {@link #PERIOD} edges and with the symmetry of the
 * p6m wallpaper group (turns by 60 degrees and mirrors). Commons describes it as a fractalizing
 * uniform 29-11 tiling "which enlarges the truncated trihexagonal tiling by precisely itself":
 * the 4.6.12 tiling has lattice constant 3 + √3, and this one is that dilated by 3 + 3√3, so
 * {@code PERIOD = (3 + √3)(3 + 3√3) = 18 + 12√3}, about 38.78 edges.
 *
 * <p>Source of the picture: "Planar Tiling Fractalizing the Truncated Trihexagonal Tiling" on
 * Wikimedia Commons (CC0 / public domain), from "Euclidean tilings by convex regular polygons" on
 * Wikipedia, "Fractalizing k-uniform tilings". Its SVG builds the picture from one motif with a
 * mirror, turns by 60, 120 and 240 degrees about (0, 246) and translations. The tiles here were
 * read from that motif once, each cut piece joined to its whole polygon, and checked: all regular,
 * one edge, edge to edge, and 342 triangles, 288 squares, 75 hexagons and 60 dodecagons, whose
 * areas add up to the lattice cell's {@code (18 + 12√3)² √3 / 2}. What is kept is exact, not the
 * SVG's rounded numbers: a tile is a corner (a {@link Cyclotomic}) and the direction of its first
 * edge, and the others follow from turning by 360° / n; {@link #ORBITS} holds one tile of each
 * orbit under the group, and {@link #cell} makes the rest of the period by the group. A motif is its lattice's
 * first translation and the tiles of one period.
 */
final class FractalMotif {

    /**
     * The lattice constant, in edges: {@code 18 + 12√3}. Its two translations are {@link #lattice} and it turned by
     * 60 degrees.
     */
    static final double PERIOD = 18 + 12 * Math.sqrt(3.0);

    /**
     * One tile of each orbit under the group: sides, the corner it starts at ({@code a, b, c, d}) and the first edge's
     * direction in 30 degrees.
     */
    private static final String ORBITS = """
            3 1 1 0 0 4; 3 0 6 8 5 3; 3 0 6 8 6 9; 3 0 7 8 5 0; 3 1 7 9 5 6; 3 1 2 2 0 0;
            3 2 2 2 0 6; 3 1 3 3 0 5; 3 1 2 3 1 11; 3 1 3 3 1 9; 3 2 4 3 0 6; 3 2 8 8 4 4;
            3 2 8 8 4 6; 3 2 4 2 0 0; 3 2 5 4 0 8; 3 3 5 3 0 6; 3 2 6 4 0 5; 3 2 6 4 0 3;
            3 2 7 4 0 5; 3 3 7 4 0 6; 3 2 8 7 4 9; 3 2 9 7 2 3; 3 2 9 7 3 9; 3 3 10 7 2 4;
            3 2 10 8 2 10; 3 3 7 3 0 0; 3 3 8 5 0 8; 3 4 8 3 0 2; 3 3 8 5 0 1; 3 3 9 5 0 3;
            3 3 10 5 0 5; 3 4 10 5 0 6; 3 4 10 4 0 0; 3 5 11 6 0 10; 3 6 11 6 1 4; 4 0 1 1 0 5;
            4 0 0 1 1 11; 4 0 2 4 1 10; 4 0 3 4 2 2; 4 0 4 5 2 0; 4 0 6 7 4 7; 4 0 6 7 5 2;
            4 0 7 8 5 2; 4 2 2 1 0 4; 4 1 3 3 0 7; 4 2 3 2 0 1; 4 2 6 4 1 4; 4 1 6 6 2 5;
            4 2 7 6 2 3; 4 1 8 9 4 5; 4 2 4 3 0 10; 4 2 5 4 0 10; 4 3 6 3 0 1; 4 2 8 6 1 10;
            4 2 9 6 2 2; 4 2 9 7 3 2; 4 2 10 7 2 2; 4 4 7 3 0 1; 4 3 8 5 0 10; 4 3 10 5 0 7;
            4 3 10 8 2 8; 4 5 10 4 0 1; 4 5 11 6 0 3; 4 5 11 6 1 9; 6 0 -1 0 0 11; 6 1 1 2 0 6;
            6 0 1 4 3 9; 6 0 3 5 4 7; 6 0 4 7 5 11; 6 1 4 5 2 11; 6 1 5 6 3 11; 6 2 8 6 3 7;
            6 4 11 8 1 6; 6 5 11 6 0 6; 6 6 13 6 -1 3; 12 0 0 2 1 11; 12 1 5 6 3 3; 12 0 3 4 2 9;
            12 0 7 8 5 7; 12 1 7 6 2 7; 12 2 9 6 2 9;
            """;

    private static final double ROOT3 = Math.sqrt(3.0);
    /**
     * A tile's centre may sit this far from a lattice cell's edge and be counted in it: a rounding allowance, the true
     * distances are algebraic.
     */
    private static final double ROUNDING = 1e-9;

    /** The motif of the fractalizing truncated trihexagonal tiling. */
    static final FractalMotif TRIHEXAGONAL = new FractalMotif(new Cyclotomic(18, 24, 0, -12), ORBITS);

    private final Cyclotomic along;
    private final Cyclotomic turned;
    private final List<List<Cyclotomic>> tiles;

    /**
     * The motif of the lattice of {@code along} and it turned by 60 degrees, made of {@code orbits} as
     * {@link #ORBITS}.
     */
    private FractalMotif(Cyclotomic along, String orbits) {
        this.along = along;
        this.turned = along.turn(2);
        this.tiles = cell(orbits);
    }

    /**
     * The tiles of one period, counter-clockwise, each with its centre in the lattice cell from (0, 0) along both
     * translations.
     */
    List<List<Cyclotomic>> tiles() {
        return tiles;
    }

    /**
     * The lattice translation {@code coefficientA L + coefficientB L'}: {@code L} is {@link #PERIOD} along x,
     * {@code L'} the same turned 60 degrees.
     */
    Cyclotomic lattice(int coefficientA, int coefficientB) {
        return along.times(coefficientA).plus(turned.times(coefficientB));
    }

    /** Mean tile area, in squared edges: the period's area over the number of tiles. */
    double meanArea() {
        return PERIOD * PERIOD * ROOT3 / 2 / tiles.size();
    }

    private List<List<Cyclotomic>> cell(String orbits) {
        Map<List<Cyclotomic>, List<Cyclotomic>> byCorners = new LinkedHashMap<>();
        for (String row : orbits.strip().split(";")) {
            List<Cyclotomic> tile = tile(Arrays.stream(row.trim().split(" ")).mapToInt(Integer::parseInt).toArray());
            for (int mirrored = 0; mirrored < 2; mirrored++) {
                for (int turns = 0; turns < 6; turns++) {
                    List<Cyclotomic> image = inCell(image(tile, mirrored == 1, 2 * turns));
                    byCorners.putIfAbsent(canonical(image), image);
                }
            }
        }
        return List.copyOf(byCorners.values());
    }

    private static List<Cyclotomic> tile(int[] orbit) {
        List<Cyclotomic> corners = new ArrayList<>(orbit[0]);
        Cyclotomic corner = new Cyclotomic(orbit[1], orbit[2], orbit[3], orbit[4]);
        for (int i = 0; i < orbit[0]; i++) {
            corners.add(corner);
            corner = corner.plus(Cyclotomic.step(orbit[5] + i * (12 / orbit[0])));
        }
        return corners;
    }

    /**
     * The tile mirrored in the x axis (if {@code mirrored}) and then turned {@code steps} times 30 degrees, still
     * counter-clockwise.
     */
    private static List<Cyclotomic> image(List<Cyclotomic> tile, boolean mirrored, int steps) {
        List<Cyclotomic> image = new ArrayList<>(tile.size());
        for (Cyclotomic corner : tile) {
            Cyclotomic moved = mirrored ? corner.mirror() : corner;
            image.add(moved.turn(steps));
        }
        if (mirrored) {
            Collections.reverse(image);
        }
        return image;
    }

    /**
     * The tile moved by whole translations until its centre is in the lattice cell {@code [0, 1) x [0, 1)} of the two
     * translations.
     */
    private List<Cyclotomic> inCell(List<Cyclotomic> tile) {
        double centreX = tile.stream().mapToDouble(Cyclotomic::x).average().orElseThrow();
        double centreY = tile.stream().mapToDouble(Cyclotomic::y).average().orElseThrow();
        double alongSecond = centreY / (PERIOD * ROOT3 / 2);
        double alongFirst = (centreX - centreY / ROOT3) / PERIOD;
        Cyclotomic shift = lattice((int) -Math.floor(alongFirst + ROUNDING), (int) -Math.floor(alongSecond + ROUNDING));
        return tile.stream().map(corner -> corner.plus(shift)).toList();
    }

    /** The tile's corners in order of position, the same for a tile however its corner list starts. */
    private static List<Cyclotomic> canonical(List<Cyclotomic> tile) {
        return tile.stream().sorted(Comparator.comparingInt(Cyclotomic::a).thenComparingInt(Cyclotomic::b)
                .thenComparingInt(Cyclotomic::c).thenComparingInt(Cyclotomic::d)).toList();
    }
}
