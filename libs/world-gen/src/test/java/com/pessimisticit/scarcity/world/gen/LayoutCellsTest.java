package com.pessimisticit.scarcity.world.gen;

import static org.assertj.core.api.Assertions.assertThat;

import com.pessimisticit.scarcity.world.model.Cell;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Materials;
import com.pessimisticit.scarcity.world.model.Position;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.SplittableRandom;
import java.util.function.LongFunction;
import java.util.stream.LongStream;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

/** The cells a {@link Layout} emits, and the walls made from them (#352), for every tiling in {@link #TILINGS}. */
class LayoutCellsTest {

    private static final double MOVER = 0.3;
    private static final double W = 24.0;
    private static final double H = 18.0;
    /** How far a border vertex may sit inside the bounds: none, a vertex on a side has that side's coordinate. */
    private static final double EPS = 0.0;
    private static final Patch PATCH = Patch.regular(new Position(W / 2, H / 2), 4.0, 6, 0.0);

    /** A tessellation's area maker, named for the test report. */
    record Tiling(String name, LongFunction<Layout> make) {
        @Override
        public String toString() {
            return name;
        }
    }

    /** One line per tiling: a new tiling is added here and runs every test below. */
    static final List<Tiling> TILINGS = List.of(
            new Tiling("squares", seed -> layout(new Tessellation.Squares(),
                    new RoomsAndCorridors(RoomsAndCorridors.Settings.DEFAULT), seed)),
            new Tiling("voronoi", seed -> cavesOn(Tessellation.Voronoi.DEFAULT, seed)),
            new Tiling("penrose", seed -> cavesOn(Tessellation.Penrose.DEFAULT, seed)),
            new Tiling("hexagons", seed -> cavesOn(new Tessellation.Hexagons(), seed)),
            new Tiling("rhombille", seed -> cavesOn(new Tessellation.Rhombille(), seed)),
            new Tiling("fractalizing", seed -> cavesOn(new Tessellation.Fractalizing(), seed)),
            new Tiling("rhombitrihexagonal", seed -> cavesOn(new Tessellation.Rhombitrihexagonal(), seed)),
            new Tiling("inlaid", seed -> layout(new Tessellation.Inlaid(Tessellation.Voronoi.DEFAULT,
                    new Tessellation.Hexagons(), PATCH), new CaveGenerator(CaveGenerator.Settings.DEFAULT, PATCH),
                    seed)),
            new Tiling("fortress", LayoutCellsTest::fortified));

    private static Layout fortified(long seed) {
        double box = 36.0;
        double side = Fortress.leastSide(MOVER);
        Fortress fortress = Fortress.fit(List.of(new Position(0.0, 0.0), new Position(box, 0.0),
                new Position(box, box), new Position(0.0, box)), side, MOVER,
                new Chance(new SplittableRandom(seed))).orElseThrow();
        return new WorldGen(fortress.tessellation(Tessellation.Penrose.DEFAULT),
                new CaveGenerator(CaveGenerator.Settings.DEFAULT, fortress))
                .make(new WorldGen.Frame(box, box, side, new Outline.Box()), MOVER, new SplittableRandom(seed));
    }

    private static Layout cavesOn(Tessellation tessellation, long seed) {
        return layout(tessellation, new CaveGenerator(CaveGenerator.Settings.DEFAULT), seed);
    }

    private static Layout layout(Tessellation tessellation, Generator generator, long seed) {
        return new WorldGen(tessellation, generator).make(Frames.box(W, H, MOVER), MOVER, new SplittableRandom(seed));
    }

    /**
     * 50 seeds per tiling (#441; 200 before). The box is fixed at 24 x 18, so more seeds only
     * redraw the same kind of area: the sweep over box sizes and sides is
     * {@link TessellationRangesTest}, and {@link PolygonGraph} checks every tiling it is given.
     */
    static LongStream seeds() {
        return LongStream.range(0, 50);
    }

    static Stream<Tiling> tilings() {
        return TILINGS.stream();
    }

    /** Every tiling with each seed. */
    static Stream<Arguments> tilingsAndSeeds() {
        return TILINGS.stream().flatMap(tiling -> seeds().mapToObj(seed -> Arguments.of(tiling, seed)));
    }

    /** Every edge with no neighbour lies along one side of the tessellation's bounds. */
    private static void assertTilingEndsOnlyAtTheBounds(Layout layout, long seed) {
        List<Position> bounds = bounds(layout.cells());
        for (Cell cell : layout.cells()) {
            List<Position> polygon = cell.polygon();
            for (int i = 0; i < polygon.size(); i++) {
                if (cell.neighbours().get(i).cell() == null) {
                    Position start = polygon.get(i);
                    Position end = polygon.get((i + 1) % polygon.size());
                    assertThat(onOneSide(start, end, bounds))
                            .as("seed %d: cell %s edge %s-%s has no neighbour inside the bounds",
                                    seed, cell.id(), start, end)
                            .isTrue();
                }
            }
        }
    }

    private static List<Position> bounds(List<Cell> cells) {
        double[] box = {Double.MAX_VALUE, Double.MAX_VALUE, -Double.MAX_VALUE, -Double.MAX_VALUE};
        for (Cell cell : cells) {
            for (Position p : cell.polygon()) {
                box[0] = Math.min(box[0], p.x());
                box[1] = Math.min(box[1], p.y());
                box[2] = Math.max(box[2], p.x());
                box[3] = Math.max(box[3], p.y());
            }
        }
        return List.of(new Position(box[0], box[1]), new Position(box[2], box[3]));
    }

    private static boolean onOneSide(Position from, Position to, List<Position> bounds) {
        Position lo = bounds.get(0);
        Position hi = bounds.get(1);
        return near(from.x(), lo.x()) && near(to.x(), lo.x()) || near(from.x(), hi.x()) && near(to.x(), hi.x())
                || near(from.y(), lo.y()) && near(to.y(), lo.y()) || near(from.y(), hi.y()) && near(to.y(), hi.y());
    }

    private static boolean near(double actual, double bound) {
        return Math.abs(actual - bound) <= EPS;
    }

    @ParameterizedTest
    @MethodSource("tilingsAndSeeds")
    void areasTileUpToTheirBounds(Tiling tiling, long seed) {
        assertTilingEndsOnlyAtTheBounds(tiling.make().apply(seed), seed);
    }

    @ParameterizedTest
    @MethodSource("tilings")
    void aLayoutHoldsItsOpenCellsAsFloorWithConsistentValues(Tiling tiling) {
        for (long seed = 0; seed < 20; seed++) {
            Layout layout = tiling.make().apply(seed);
            List<Cell> floor = layout.cells().stream().filter(cell -> cell.kind() == Cell.Kind.FLOOR).toList();
            assertThat(floor).extracting(Cell::polygon).containsExactlyInAnyOrderElementsOf(layout.openCells());
            assertThat(layout.cells()).extracting(Cell::id).doesNotHaveDuplicates();
            assertThat(layout.cellMesh().cells()).isEqualTo(layout.cells());
            assertThat(layout.cellMesh().recomputed().cells()).isEqualTo(layout.cells());
        }
    }

    @ParameterizedTest
    @MethodSource("tilings")
    void cellIdsAreDrawnFromTheSeed(Tiling tiling) {
        assertThat(tiling.make().apply(3).cells()).isEqualTo(tiling.make().apply(3).cells());
        assertThat(tiling.make().apply(3).cells()).extracting(Cell::id)
                .isNotEqualTo(tiling.make().apply(4).cells().stream().map(Cell::id).toList());
    }

    @Test
    void cellIdsAreDrawnAfterEveryChoice() {
        // The plan is the generator's alone: ids come after its choices.
        Chance chance = new Chance(new SplittableRandom(3));
        VoronoiGraph graph = new VoronoiGraph(W, H, Tessellation.Voronoi.sites(W, H, WorldGen.cellSize(MOVER)),
                Tessellation.Voronoi.DEFAULT.relaxations(), chance);
        Plan plan = new CaveGenerator(CaveGenerator.Settings.DEFAULT)
                .generate(graph, chance, MOVER + WorldGen.MARGIN);
        Layout voronoi = cavesOn(Tessellation.Voronoi.DEFAULT, 3);
        assertThat(voronoi.up()).isEqualTo(graph.centroid(plan.up()));
        assertThat(voronoi.down()).isEqualTo(graph.centroid(plan.down()));
    }

    @ParameterizedTest
    @MethodSource("tilingsAndSeeds")
    void wallsFromCellsAreTheSameRockAsTheOutlines(Tiling tiling, long seed) {
        Layout layout = tiling.make().apply(seed);
        var material = Materials.standard().all().getFirst();
        List<Entity> fromCells = layout.cellWalls(material);
        List<Entity> polygons = layout.walls();
        assertThat(fromCells).hasSameSizeAs(polygons);
        Set<String> named = new HashSet<>();
        for (Entity wall : fromCells) {
            assertThat(wall.cell()).isNotNull();
            assertThat(wall.polygon()).isNull();
            assertThat(wall.material()).isEqualTo(material.name());
            assertThat(named.add(wall.cell())).isTrue();
        }
        Set<List<Position>> cellPolygons = new HashSet<>();
        layout.cells().stream()
                .filter(cell -> named.contains(cell.id()))
                .forEach(cell -> cellPolygons.add(cell.polygon()));
        assertThat(cellPolygons).isEqualTo(new HashSet<>(polygons.stream().map(Entity::polygon).toList()));
    }
}
