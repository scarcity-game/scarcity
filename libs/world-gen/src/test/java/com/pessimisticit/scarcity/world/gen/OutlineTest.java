package com.pessimisticit.scarcity.world.gen;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import com.pessimisticit.scarcity.world.model.Cell;
import com.pessimisticit.scarcity.world.model.Position;
import java.util.BitSet;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.SplittableRandom;
import java.util.stream.Collectors;
import java.util.stream.LongStream;
import java.util.stream.Stream;
import org.junit.jupiter.api.Named;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

/** {@link Outline}: areas that aren't a box (#387), convex or not, on every tessellation and generator. */
class OutlineTest {

    private static final double DIVER = 0.3;
    private static final double W = 24.0;
    private static final double H = 18.0;
    private static final double ROUNDING = 1e-6;

    private static final List<Tessellation> TESSELLATIONS = List.of(new Tessellation.Squares(),
            Tessellation.Voronoi.DEFAULT, Tessellation.Penrose.DEFAULT);

    private static final List<Generator> GENERATORS = List.of(
            new RoomsAndCorridors(RoomsAndCorridors.Settings.DEFAULT),
            new CaveGenerator(CaveGenerator.Settings.DEFAULT));

    /**
     * 20 seeds per pair (#441; 50 before): each draws a new star, and the stars' own shapes are checked over 100 seeds
     * above.
     */
    static Stream<Arguments> pairs() {
        return TESSELLATIONS.stream().flatMap(tessellation -> GENERATORS.stream()
                .flatMap(generator -> LongStream.range(0, 20)
                        .mapToObj(seed -> Arguments.of(Named.of(tessellation.type(), tessellation),
                                Named.of(generator.type(), generator), seed))));
    }

    static Stream<Arguments> polygonPairs() {
        return Stream.of(3, 5, 6, 8).flatMap(sides -> TESSELLATIONS.stream().flatMap(tessellation -> GENERATORS.stream()
                .flatMap(generator -> LongStream.range(0, 8)
                        .mapToObj(seed -> Arguments.of(sides, Named.of(tessellation.type(), tessellation),
                                Named.of(generator.type(), generator), seed)))));
    }

    static LongStream seeds() {
        return LongStream.range(0, 100);
    }

    private static List<Position> star(long seed) {
        return Outline.Star.DEFAULT.draw(W, H, new Chance(new SplittableRandom(seed)));
    }

    @ParameterizedTest
    @MethodSource("seeds")
    void aStarIsASimplePolygonInTheBoxCounterClockwise(long seed) {
        List<Position> star = star(seed);
        assertThat(star.size()).isBetween(5, 12);
        assertThat(star)
                .allMatch(position -> position.x() >= 0 && position.x() <= W && position.y() >= 0 && position.y() <= H);
        assertThat(area(star)).isPositive();
        for (int i = 0; i < star.size(); i++) {
            for (int j = i + 2; j < star.size(); j++) {
                if (i == 0 && j == star.size() - 1) {
                    continue;
                }
                assertThat(crosses(star.get(i), star.get((i + 1) % star.size()), star.get(j),
                        star.get((j + 1) % star.size()))).as("edges %d and %d", i, j).isFalse();
            }
        }
    }

    @Test
    void mostStarsAreNotConvex() {
        // 69 of the first 100 with the default settings; the rest are convex but not boxes.
        long concave = LongStream.range(0, 100).filter(seed -> !convex(star(seed))).count();
        assertThat(concave).isGreaterThan(50);
    }

    @ParameterizedTest
    @MethodSource("sides")
    void aPolygonIsRegularUpToTheBoxsAspectStandsOnASideAndTouchesEveryEdge(int numberOfSides) {
        List<Position> polygon = Outline.Polygon.stretched(numberOfSides, W, H);
        assertThat(polygon).hasSize(numberOfSides);
        assertThat(area(polygon)).isPositive();
        assertThat(convex(polygon)).isTrue();
        assertThat(polygon.stream().mapToDouble(Position::x).min().orElseThrow()).isCloseTo(0.0, within(1e-9));
        assertThat(polygon.stream().mapToDouble(Position::x).max().orElseThrow()).isCloseTo(W, within(1e-9));
        assertThat(polygon.stream().mapToDouble(Position::y).min().orElseThrow()).isCloseTo(0.0, within(1e-9));
        assertThat(polygon.stream().mapToDouble(Position::y).max().orElseThrow()).isCloseTo(H, within(1e-9));
        assertThat(polygon.get(0).y()).as("a flat base").isCloseTo(polygon.get(numberOfSides - 1).y(), within(1e-9));
        // Squashed back to its own aspect, every side is as long as the others and every vertex as far out.
        double sx = polygon.stream().mapToDouble(Position::x).max().orElseThrow() / unitWidth(numberOfSides);
        double sy = H / unitHeight(numberOfSides);
        double cx = W / 2;
        double cy = polygon.get(0).y() - sy * Math.sin(-Math.PI / 2 + Math.PI / numberOfSides);
        for (Position position : polygon) {
            assertThat(Math.hypot((position.x() - cx) / sx, (position.y() - cy) / sy)).isCloseTo(1.0, within(1e-9));
        }
        assertThat(area(polygon) / (W * H)).isGreaterThanOrEqualTo(Outline.Polygon.DEFAULT.leastShare() - 1e-12);
    }

    static Stream<Integer> sides() {
        return Stream.of(3, 5, 6, 7, 8);
    }

    private static double unitWidth(int numberOfSides) {
        return extent(numberOfSides, true);
    }

    private static double unitHeight(int numberOfSides) {
        return extent(numberOfSides, false);
    }

    private static double extent(int numberOfSides, boolean x) {
        double min = Double.POSITIVE_INFINITY;
        double max = Double.NEGATIVE_INFINITY;
        for (int i = 0; i < numberOfSides; i++) {
            double angle = -Math.PI / 2 + Math.PI / numberOfSides + 2 * Math.PI * i / numberOfSides;
            double value = x ? Math.cos(angle) : Math.sin(angle);
            min = Math.min(min, value);
            max = Math.max(max, value);
        }
        return max - min;
    }

    @Test
    void aPolygonsSidesAreDrawnAndFourIsTheBox() {
        Set<Integer> seen = new HashSet<>();
        for (long seed = 0; seed < 60; seed++) {
            Chance chance = new Chance(new SplittableRandom(seed));
            List<Position> polygon = Outline.Polygon.DEFAULT.draw(W, H, chance);
            seen.add(polygon == null ? 4 : polygon.size());
        }
        assertThat(seen).containsExactlyInAnyOrder(3, 4, 5, 6, 7, 8);
        assertThat(Outline.Polygon.DEFAULT.leastShare()).isCloseTo(0.5, within(1e-9));
        assertThat(Outline.Polygon.DEFAULT.params()).containsEntry("minSides", 3).containsEntry("maxSides", 8);
    }

    @Test
    void containsFollowsTheEvenOddRuleOnANotchedSquare() {
        // A square with a notch cut from the top, down to y = 2.
        List<Position> notched = List.of(new Position(0, 0), new Position(4, 0), new Position(4, 4),
                new Position(3, 4), new Position(2, 2), new Position(1, 4), new Position(0, 4));
        assertThat(Outline.contains(notched, new Position(2, 1))).isTrue();
        assertThat(Outline.contains(notched, new Position(2, 3))).isFalse();
        assertThat(Outline.contains(notched, new Position(0.5, 3.5))).isTrue();
        assertThat(Outline.contains(notched, new Position(5, 1))).isFalse();
    }

    @Test
    void theBoxLeavesEveryLevelAsItWas() {
        for (long seed = 0; seed < 5; seed++) {
            WorldGen worldGen = new WorldGen(new Tessellation.Squares(),
                    new RoomsAndCorridors(RoomsAndCorridors.Settings.DEFAULT));
            Layout before = worldGen.make(Frames.box(W, H, DIVER), DIVER, new SplittableRandom(seed));
            Layout boxed = worldGen.make(new WorldGen.Frame(W, H, WorldGen.cellSize(DIVER), new Outline.Box()), DIVER,
                    new SplittableRandom(seed));
            assertThat(boxed).isEqualTo(before);
        }
    }

    @ParameterizedTest(name = "{0} with {1}, seed {2}")
    @MethodSource("pairs")
    void aStarShapedLevelIsCrossableAndEndsInItsOuterCells(Tessellation tessellation, Generator generator, long seed) {
        crossableAndEndsInItsOuterCells(Outline.Star.DEFAULT, tessellation, generator, seed);
    }

    @ParameterizedTest(name = "{0}-gon, {1} with {2}, seed {3}")
    @MethodSource("polygonPairs")
    void aPolygonLevelIsCrossableAndEndsInItsOuterCells(int numberOfSides, Tessellation tessellation,
            Generator generator, long seed) {
        crossableAndEndsInItsOuterCells(
                new Outline.Polygon(numberOfSides, numberOfSides), tessellation, generator, seed);
    }

    private static void crossableAndEndsInItsOuterCells(Outline outline, Tessellation tessellation,
            Generator generator, long seed) {
        Layout layout = new WorldGen(tessellation, generator).make(
                new WorldGen.Frame(W, H, WorldGen.cellSize(DIVER), outline), DIVER, new SplittableRandom(seed));
        Chance chance = new Chance(new SplittableRandom(seed));
        List<Position> star = outline.draw(W, H, chance);
        CellGraph graph = tessellation.make(W, H, WorldGen.cellSize(DIVER), chance).within(star);
        Plan plan = generator.generate(graph, chance, DIVER + WorldGen.MARGIN);

        assertThat(layout.cells()).hasSize(graph.size());
        assertThat(layout.cells()).allMatch(cell -> Outline.contains(star, VoronoiCells.centroid(cell.polygon())));
        BitSet open = plan.open();
        assertThat(new Navigation(graph, open, DIVER + WorldGen.MARGIN - ROUNDING).regions())
                .anyMatch(region -> region.get(plan.up()) && region.get(plan.down()));

        Set<String> outer = Set.copyOf(layout.outer());
        Set<String> edge = layout.cells().stream().filter(cell -> onEdge(cell, layout.cells())).map(Cell::id)
                .collect(Collectors.toSet());
        assertThat(outer).as("the outer cells are those with an edge no cell shares").isEqualTo(edge);
        assertThat(layout.cells())
                .filteredOn(cell -> outer.contains(cell.id()))
                .allMatch(cell -> cell.kind() != Cell.Kind.FLOOR);
    }

    private static boolean onEdge(Cell cell, List<Cell> cells) {
        List<Position> polygon = cell.polygon();
        for (int i = 0; i < polygon.size(); i++) {
            Position first = polygon.get(i);
            Position second = polygon.get((i + 1) % polygon.size());
            boolean shared = cells.stream()
                    .filter(other -> other != cell)
                    .anyMatch(other -> holds(other.polygon(), second, first));
            if (!shared) {
                return true;
            }
        }
        return false;
    }

    private static boolean holds(List<Position> polygon, Position startPoint, Position endPoint) {
        for (int i = 0; i < polygon.size(); i++) {
            if (polygon.get(i).equals(startPoint) && polygon.get((i + 1) % polygon.size()).equals(endPoint)) {
                return true;
            }
        }
        return false;
    }

    private static double area(List<Position> polygon) {
        double twice = 0.0;
        for (int i = 0; i < polygon.size(); i++) {
            Position first = polygon.get(i);
            Position second = polygon.get((i + 1) % polygon.size());
            twice += first.x() * second.y() - second.x() * first.y();
        }
        return twice / 2;
    }

    private static boolean convex(List<Position> polygon) {
        for (int i = 0; i < polygon.size(); i++) {
            Position first = polygon.get(i);
            Position second = polygon.get((i + 1) % polygon.size());
            Position third = polygon.get((i + 2) % polygon.size());
            if ((second.x() - first.x()) * (third.y() - second.y())
                    - (second.y() - first.y()) * (third.x() - second.x()) < 0) {
                return false;
            }
        }
        return true;
    }

    private static boolean crosses(Position startPoint, Position endPoint, Position first, Position second) {
        double d1 = cross(startPoint, endPoint, first);
        double d2 = cross(startPoint, endPoint, second);
        double d3 = cross(first, second, startPoint);
        double d4 = cross(first, second, endPoint);
        return (d1 > 0) != (d2 > 0) && (d3 > 0) != (d4 > 0);
    }

    private static double cross(Position first, Position second, Position third) {
        return (second.x() - first.x()) * (third.y() - first.y()) - (second.y() - first.y()) * (third.x() - first.x());
    }
}
