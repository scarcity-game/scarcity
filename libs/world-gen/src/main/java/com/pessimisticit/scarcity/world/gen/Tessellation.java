package com.pessimisticit.scarcity.world.gen;

import com.pessimisticit.scarcity.world.model.Position;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * A way of cutting a {@code width} by {@code height} metre box from (0, 0) into cells (#386),
 * sized by {@code side}: the cells' mean area is about {@code side²}, so generated areas of every
 * tessellation have about as many cells. {@link WorldGen#make} gives it
 * {@link WorldGen#cellSize}.
 */
public interface Tessellation {

    /** Its name in an area's log ({@code tessellation.type}). */
    String type();

    /** Its parameters as an area's log gives them ({@code tessellation.params}). */
    Map<String, Object> params(double width, double height, double side);

    /** The cells, any choice drawn from {@code chance}. */
    CellGraph make(double width, double height, double side, Chance chance);

    /** Squares of {@code side}, as many as fit (#234). */
    record Squares() implements Tessellation {

        @Override
        public String type() {
            return "squares";
        }

        @Override
        public Map<String, Object> params(double width, double height, double side) {
            Map<String, Object> params = new LinkedHashMap<>();
            params.put("cols", (int) Math.floor(width / side));
            params.put("rows", (int) Math.floor(height / side));
            params.put("size", side);
            return params;
        }

        @Override
        public CellGraph make(double width, double height, double side, Chance chance) {
            return new SquareGrid((int) Math.floor(width / side), (int) Math.floor(height / side), side);
        }
    }

    /**
     * A Voronoi tessellation ({@link VoronoiGraph}) of {@link #sites} sites and {@code relaxations} rounds of Lloyd
     * relaxation (#312).
     */
    record Voronoi(int relaxations) implements Tessellation {

        public static final Voronoi DEFAULT = new Voronoi(3);

        /** The sites for cells of mean area {@code side²}, at least 3. */
        public static int sites(double width, double height, double side) {
            return Math.max(3, (int) Math.round(width * height / (side * side)));
        }

        @Override
        public String type() {
            return "voronoi";
        }

        @Override
        public Map<String, Object> params(double width, double height, double side) {
            Map<String, Object> params = new LinkedHashMap<>();
            params.put("width", width);
            params.put("height", height);
            params.put("sites", sites(width, height, side));
            params.put("relaxations", relaxations);
            return params;
        }

        @Override
        public CellGraph make(double width, double height, double side, Chance chance) {
            return new VoronoiGraph(width, height, sites(width, height, side), relaxations, chance);
        }
    }

    /**
     * An aperiodic Penrose rhomb tiling ({@link PenroseGraph}), rhombs of side {@code edge} times
     * {@code side}. By default ({@link #MEAN_AREA_EDGE}) the mean rhomb area is {@code side²}:
     * thick and thin rhombs come in the golden ratio, so the mean area is
     * {@code (φ sin 72° + sin 36°) / (φ + 1)} of a rhomb's side squared.
     */
    record Penrose(double edge) implements Tessellation {

        private static final double PHI = (1 + Math.sqrt(5)) / 2;

        /** The rhombs' side, in units of {@code side}, for a mean area of {@code side²}: about 1.11. */
        public static final double MEAN_AREA_EDGE = 1 / Math.sqrt(
                (PHI * Math.sin(Math.toRadians(72)) + Math.sin(Math.toRadians(36))) / (PHI + 1));

        public static final Penrose DEFAULT = new Penrose(MEAN_AREA_EDGE);

        @Override
        public String type() {
            return "penrose";
        }

        @Override
        public Map<String, Object> params(double width, double height, double side) {
            Map<String, Object> params = new LinkedHashMap<>();
            params.put("width", width);
            params.put("height", height);
            params.put("edge", edge * side);
            return params;
        }

        @Override
        public CellGraph make(double width, double height, double side, Chance chance) {
            return new PenroseGraph(width, height, edge * side, chance);
        }
    }

    /**
     * Regular hexagons ({@link HexLattice}) of mean area {@code side²}, so a hexagon's side is
     * {@code side √(2 / 3√3)}, clipped to the box (#419). Every interior cell has six neighbours.
     */
    record Hexagons() implements LatticeTiling {

        /** A hexagon's side, in units of {@code side}, for an area of {@code side²}: about 0.62. */
        public static final double EDGE = Math.sqrt(2 / (3 * Math.sqrt(3)));

        @Override
        public String type() {
            return "hexagons";
        }

        @Override
        public double edge() {
            return EDGE;
        }

        @Override
        public CellGraph make(double width, double height, double side, Chance chance) {
            return latticeGraph(new HexLattice(width, height, EDGE * side, chance).hexagons(),
                    width, height);
        }
    }

    /**
     * The rhombille tiling (#420): each hexagon of {@link HexLattice} cut into three rhombs through
     * its centre, 60 and 120 degrees, of mean area {@code side²}, so a rhomb's side is
     * {@code side √(2 / √3)}. Cells meet three or six at a vertex.
     */
    record Rhombille() implements LatticeTiling {

        /** A rhomb's side, in units of {@code side}, for an area of {@code side²}: about 1.07. */
        public static final double EDGE = Math.sqrt(2 / Math.sqrt(3));

        @Override
        public String type() {
            return "rhombille";
        }

        @Override
        public double edge() {
            return EDGE;
        }

        @Override
        public CellGraph make(double width, double height, double side, Chance chance) {
            return latticeGraph(new HexLattice(width, height, EDGE * side, chance).rhombs(),
                    width, height);
        }
    }

    /**
     * The rhombitrihexagonal tiling, 3.4.6.4 (#1753, {@link RhombitrihexagonalLattice}): regular triangles, squares and
     * hexagons of one edge, of mean area {@code side²}. A period of one hexagon, three squares and two triangles has
     * area {@code (3 + 2 √3) edge²}, so the edge is {@code side √(6 / (3 + 2 √3))}, about 0.96 {@code side}. A hexagon
     * is 6 times a triangle and a square 2.3 times; triangles are too narrow for a passer, so ways through them are
     * widened as everywhere. A hexagon is centred on {@code anchor}; with none, where the lattice is is drawn.
     */
    record Rhombitrihexagonal(Position anchor) implements LatticeTiling {

        /** The edge, in units of {@code side}, for a mean cell area of {@code side²}: about 0.96. */
        public static final double EDGE = Math.sqrt(6 / (3 + 2 * Math.sqrt(3)));

        /** The tiling with its lattice drawn. */
        public Rhombitrihexagonal() {
            this(null);
        }

        @Override
        public String type() {
            return "rhombitrihexagonal";
        }

        @Override
        public Map<String, Object> params(double width, double height, double side) {
            Map<String, Object> params = LatticeTiling.super.params(width, height, side);
            if (anchor != null) {
                params.put("anchor", anchor);
            }
            return params;
        }

        @Override
        public double edge() {
            return EDGE;
        }

        @Override
        public CellGraph make(double width, double height, double side, Chance chance) {
            RhombitrihexagonalLattice lattice = anchor == null
                    ? new RhombitrihexagonalLattice(width, height, EDGE * side, chance)
                    : new RhombitrihexagonalLattice(width, height, EDGE * side, anchor);
            return latticeGraph(lattice.cells(), width, height);
        }
    }

    /**
     * The fractalizing truncated trihexagonal tiling (#596, {@link FractalMotif}): regular triangles,
     * squares, hexagons and dodecagons of one edge, of mean area {@code side²}, so the edge is
     * {@code side √(765 / A)} for a period of area {@code A} edges² holding 765 tiles, about
     * 0.77 {@code side}. Tiles differ a lot in size: a dodecagon is about 11 times a triangle.
     */
    record Fractalizing() implements LatticeTiling {

        /** The edge, in units of {@code side}, for a mean tile area of {@code side²}: about 0.77. */
        public static final double EDGE = 1 / Math.sqrt(FractalMotif.TRIHEXAGONAL.meanArea());

        @Override
        public String type() {
            return "fractalizing";
        }

        @Override
        public double edge() {
            return EDGE;
        }

        @Override
        public CellGraph make(double width, double height, double side, Chance chance) {
            return latticeGraph(new FractalLattice(width, height, EDGE * side, chance).cells(),
                    width, height);
        }
    }

    /**
     * One tiling inside another (#1699): {@code outer} over the box, but inside {@code patch} {@code inner}, both cut
     * to the line between them ({@link Seam}), where cells share whole edges as everywhere. {@code outer}'s choices are
     * drawn first. The patch lies strictly inside the box.
     */
    record Inlaid(Tessellation outer, Tessellation inner, Patch patch) implements Tessellation {

        @Override
        public String type() {
            return "inlaid";
        }

        @Override
        public Map<String, Object> params(double width, double height, double side) {
            Map<String, Object> params = new LinkedHashMap<>();
            params.put("outer", logged(outer, width, height, side));
            params.put("inner", logged(inner, width, height, side));
            params.put("patch", patch.corners());
            return params;
        }

        @Override
        public CellGraph make(double width, double height, double side, Chance chance) {
            CellGraph around = outer.make(width, height, side, chance);
            return new Seam(patch, side).inlay(around, inner.make(width, height, side, chance));
        }

        private static Map<String, Object> logged(Tessellation tessellation, double width, double height, double side) {
            return Params.start()
                    .put("type", tessellation.type())
                    .put("params", tessellation.params(width, height, side))
                    .toMap();
        }
    }

    /** {@code tiling} with cells of mean area {@code side²}, whatever side it is asked for: one with its own. */
    record Sized(Tessellation tiling, double side) implements Tessellation {

        @Override
        public String type() {
            return tiling.type();
        }

        @Override
        public Map<String, Object> params(double width, double height, double asked) {
            return tiling.params(width, height, side);
        }

        @Override
        public CellGraph make(double width, double height, double asked, Chance chance) {
            return tiling.make(width, height, side, chance);
        }
    }

    /**
     * A tiling of cells of one edge, {@link #edge()} in units of {@code side}: its log parameters are the box and that
     * edge.
     */
    interface LatticeTiling extends Tessellation {

        /** The cells' edge, in units of {@code side}. */
        double edge();

        @Override
        default Map<String, Object> params(double width, double height, double side) {
            Map<String, Object> params = new LinkedHashMap<>();
            params.put("width", width);
            params.put("height", height);
            params.put("edge", edge() * side);
            return params;
        }
    }

    /** The cells of a lattice tiling, a graph of the box from (0, 0) to {@code (width, height)}. */
    private static CellGraph latticeGraph(List<List<Position>> cells, double width, double height) {
        return new PolygonGraph(cells, new Position(0.0, 0.0), new Position(width, height));
    }
}
