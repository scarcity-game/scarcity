package com.pessimisticit.scarcity.world.gen;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;

import com.pessimisticit.scarcity.world.model.ConvexOutline;
import com.pessimisticit.scarcity.world.model.Position;
import com.pessimisticit.scarcity.world.model.Shape;
import java.util.List;
import java.util.Set;
import java.util.SplittableRandom;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import org.junit.jupiter.api.Named;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

/** {@link Tessellation.Inlaid}: the seam between two tilings, over many seeds and patches (#1699). */
class InlaidTest {

    private static final double W = 24.0;
    private static final double H = 18.0;
    private static final double SIDE = WorldGen.cellSize(0.3);
    /** Metres of rounding a point may be past a line it is meant to be on or behind. */
    private static final double ROUNDING = 1e-9;
    /** How many cell sides from the line mending reaches, at most. */
    private static final double AWAY = 3.0;

    private record Nesting(Tessellation outer, Tessellation inner) {

        /** The two tilings' graphs, as {@link Tessellation.Inlaid} makes them from {@code seed}. */
        List<CellGraph> graphs(long seed) {
            Chance chance = new Chance(new SplittableRandom(seed));
            CellGraph around = outer.make(W, H, SIDE, chance);
            return List.of(around, inner.make(W, H, SIDE, chance));
        }
    }

    static Stream<Arguments> nestings() {
        return Stream.of(
                Arguments.of(Named.of("hexagons in voronoi",
                        new Nesting(Tessellation.Voronoi.DEFAULT, new Tessellation.Hexagons()))),
                Arguments.of(Named.of("rhombille in penrose",
                        new Nesting(Tessellation.Penrose.DEFAULT, new Tessellation.Rhombille()))),
                Arguments.of(Named.of("rhombitrihexagonal in voronoi",
                        new Nesting(Tessellation.Voronoi.DEFAULT, new Tessellation.Rhombitrihexagonal()))),
                Arguments.of(Named.of("anchored rhombitrihexagonal in penrose", new Nesting(
                        Tessellation.Penrose.DEFAULT,
                        new Tessellation.Rhombitrihexagonal(new Position(W / 2, H / 2))))),
                Arguments.of(Named.of("squares in hexagons",
                        new Nesting(new Tessellation.Hexagons(), new Tessellation.Squares()))));
    }

    @ParameterizedTest
    @MethodSource("nestings")
    void theTilingsMeetInWholeEdgesAlongThePatch(Nesting nesting) {
        for (long seed = 0; seed < 200; seed++) {
            assertInlaid(nesting, patch(seed), seed);
        }
    }

    /**
     * Corners exactly on vertices of the inner tiling, edges along its lines where it has straight ones: the regular
     * hexagon of 3 edges' radius round a vertex, along the lattice's directions.
     */
    @ParameterizedTest
    @MethodSource("nestings")
    void aPatchAlongTheInnerTilingsLinesIsASeamToo(Nesting nesting) {
        for (long seed = 0; seed < 100; seed++) {
            List<Position> vertices = vertices(nesting.graphs(seed).get(1));
            double edge = nesting.inner() instanceof Tessellation.LatticeTiling lattice ? lattice.edge() * SIDE : SIDE;
            Position middle = nearest(vertices, new Position(W / 2 + seed % 5 - 2, H / 2 + seed % 3 - 1));
            double turn = nesting.inner() instanceof Tessellation.Squares ? Math.PI / 4 : Math.PI / 6;
            int sides = nesting.inner() instanceof Tessellation.Squares ? 4 : 6;
            double radius = 3 * edge * (sides == 4 ? Math.sqrt(2) : 1);
            Patch regular = Patch.regular(middle, radius, sides, turn);
            assertInlaid(nesting, snapped(regular, vertices), seed);
        }
    }

    @ParameterizedTest
    @MethodSource("nestings")
    void aPatchWithCornersOnTheOuterTilingsVerticesOrEdgesIsASeamToo(Nesting nesting) {
        for (long seed = 0; seed < 100; seed++) {
            CellGraph outer = nesting.graphs(seed).get(0);
            Patch regular = Patch.regular(new Position(W / 2, H / 2), 4.0, 3 + (int) (seed % 4), seed);
            assertInlaid(nesting, snapped(regular, vertices(outer)), seed);
            assertInlaid(nesting, snapped(regular, middlesOfEdges(outer)), seed);
        }
    }

    /**
     * A patch edge passing just by a vertex of the outer tiling: the crossings of the edges that meet there are nearly
     * on top of each other, and the cells along the seam have very short edges.
     */
    @ParameterizedTest
    @MethodSource("nestings")
    void crossingsNearlyOnTopOfEachOtherLeaveValidCells(Nesting nesting) {
        for (long seed = 0; seed < 100; seed++) {
            Position vertex = nearest(vertices(nesting.graphs(seed).get(0)), new Position(W / 2 + 3, H / 2));
            double turn = 0.1 + 0.01 * seed;
            for (double miss : new double[] {1e-11, 1e-8, 1e-5}) {
                Position by = vertex.toward(turn, miss);
                double along = turn + Math.PI / 2;
                Patch patch = new Patch(List.of(by.toward(along, -2.3), by.toward(along, 1.7),
                        by.toward(turn + Math.PI, 3.5)));
                assertInlaid(nesting, patch, seed);
            }
        }
    }

    @Test
    void aPatchThatReachesTheBoxIsRefused() {
        Patch patch = Patch.regular(new Position(2.0, 9.0), 3.0, 6, 0.0);
        Tessellation inlaid = new Tessellation.Inlaid(Tessellation.Voronoi.DEFAULT, new Tessellation.Hexagons(), patch);
        assertThatThrownBy(() -> inlaid.make(W, H, SIDE, new Chance(new SplittableRandom(0))))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("patch");
    }

    @Test
    void aPatchThatIsNotConvexAndCounterClockwiseIsRefused() {
        List<Position> clockwise = List.of(new Position(1, 1), new Position(1, 2), new Position(2, 1));
        assertThatThrownBy(() -> new Patch(clockwise)).isInstanceOf(IllegalArgumentException.class);
        List<Position> inLine = List.of(new Position(1, 1), new Position(2, 1), new Position(3, 1), new Position(2, 2));
        assertThatThrownBy(() -> new Patch(inLine)).isInstanceOf(IllegalArgumentException.class);
    }

    /** A convex polygon of 3 to 12 corners on a circle well inside the box, unevenly spaced. */
    private static Patch patch(long seed) {
        SplittableRandom random = new SplittableRandom(1000 + seed);
        int sides = 3 + (int) (seed % 10);
        double radius = random.nextDouble(1.0, 6.0);
        Position middle = new Position(random.nextDouble(radius + 1, W - radius - 1),
                random.nextDouble(radius + 1, H - radius - 1));
        double turn = random.nextDouble(2 * Math.PI);
        return new Patch(IntStream.range(0, sides).mapToObj(corner -> middle.toward(
                turn + 2 * Math.PI * (corner + random.nextDouble(-0.3, 0.3)) / sides, radius)).toList());
    }

    private static List<Position> vertices(CellGraph graph) {
        return IntStream.range(0, graph.size()).boxed().flatMap(cell -> graph.polygon(cell).stream()).distinct()
                .toList();
    }

    private static List<Position> middlesOfEdges(CellGraph graph) {
        return IntStream.range(0, graph.size()).boxed()
                .flatMap(cell -> new ConvexOutline(graph.polygon(cell)).edges().stream())
                .map(edge -> edge.undirected().along(0.5)).distinct().toList();
    }

    private static Position nearest(List<Position> points, Position to) {
        return points.stream().min((first, second) -> Double.compare(first.distanceTo(to), second.distanceTo(to)))
                .orElseThrow();
    }

    private static Patch snapped(Patch patch, List<Position> points) {
        return new Patch(patch.corners().stream().map(corner -> nearest(points, corner)).toList());
    }

    /**
     * The inlaid tiling passes {@link PolygonGraph}'s check, covers the box with convex cells, each wholly inside the
     * patch or outside it, and leaves the cells away from the line as their tiling has them.
     */
    private static CellGraph assertInlaid(Nesting nesting, Patch patch, long seed) {
        List<CellGraph> graphs = nesting.graphs(seed);
        CellGraph inlaid = new Tessellation.Inlaid(nesting.outer(), nesting.inner(), patch)
                .make(W, H, SIDE, new Chance(new SplittableRandom(seed)));
        double total = 0.0;
        double inside = 0.0;
        for (int cell = 0; cell < inlaid.size(); cell++) {
            List<Position> polygon = inlaid.polygon(cell);
            // Throws unless convex, counter-clockwise and of some area: what a stored cell must be.
            double area = new Shape.Polygon(polygon).area();
            Position centroid = inlaid.centroid(cell);
            total += area;
            assertThat(new ConvexOutline(polygon).covers(centroid)).as("seed %d: %s", seed, polygon).isTrue();
            if (patch.covers(centroid)) {
                inside += area;
                assertThat(polygon).as("seed %d: inside", seed)
                        .allMatch(vertex -> new ConvexOutline(patch.corners()).distance(vertex) < ROUNDING);
            } else {
                assertThat(apart(patch.corners(), polygon)).as("seed %d: outside %s", seed, polygon).isTrue();
            }
        }
        assertThat(total).as("seed %d: area", seed).isCloseTo(boxArea(graphs.get(0)), within(1e-6));
        assertThat(inside).as("seed %d: patch area", seed)
                .isCloseTo(new ConvexOutline(patch.corners()).area(), within(1e-6));
        Set<Set<Position>> cells = IntStream.range(0, inlaid.size()).mapToObj(cell -> Set.copyOf(inlaid.polygon(cell)))
                .collect(Collectors.toSet());
        assertThat(away(patch, graphs.get(0), false)).as("seed %d: outer cells", seed).allMatch(cells::contains);
        assertThat(away(patch, graphs.get(1), true)).as("seed %d: inner cells", seed).allMatch(cells::contains);
        return inlaid;
    }

    /** The tiling's cells {@link #AWAY} or more from the line, on the given side of it, as sets of vertices. */
    private static List<Set<Position>> away(Patch patch, CellGraph tiling, boolean inside) {
        return IntStream.range(0, tiling.size()).filter(cell -> patch.covers(tiling.centroid(cell)) == inside)
                .mapToObj(tiling::polygon)
                .filter(polygon -> polygon.stream().allMatch(vertex -> patch.distance(vertex) > AWAY * SIDE))
                .map(Set::copyOf).toList();
    }

    /** How small cells get along the line (#1699): none under a tenth of a cell, very few under a quarter. */
    @ParameterizedTest
    @MethodSource("nestings")
    void noTinyCellsLineTheSeam(Nesting nesting) {
        int seam = 0;
        int small = 0;
        for (long seed = 0; seed < 300; seed++) {
            Patch patch = patch(seed);
            CellGraph inlaid = new Tessellation.Inlaid(nesting.outer(), nesting.inner(), patch)
                    .make(W, H, SIDE, new Chance(new SplittableRandom(seed)));
            for (int cell = 0; cell < inlaid.size(); cell++) {
                List<Position> polygon = inlaid.polygon(cell);
                if (polygon.stream().anyMatch(patch::onEdge)) {
                    double area = new ConvexOutline(polygon).area() / (SIDE * SIDE);
                    assertThat(area).as("seed %d: %s", seed, polygon).isGreaterThan(0.1);
                    seam++;
                    small += area < 0.25 ? 1 : 0;
                }
            }
        }
        assertThat(small).as("of %d cells at the seam, those under a quarter of a cell", seam)
                .isLessThan(seam / 1000);
    }

    /** Whether two convex polygons share no area: an edge of one has all of the other behind it. */
    private static boolean apart(List<Position> first, List<Position> second) {
        return behindAnEdge(first, second) || behindAnEdge(second, first);
    }

    private static boolean behindAnEdge(List<Position> polygon, List<Position> other) {
        return new ConvexOutline(polygon).edges().stream().anyMatch(edge -> other.stream()
                .allMatch(vertex -> edge.from().cross(edge.to(), vertex) / edge.length() < ROUNDING));
    }

    private static double boxArea(CellGraph graph) {
        Position upper = graph.bounds().get(1);
        return upper.x() * upper.y();
    }
}
