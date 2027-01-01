package com.pessimisticit.scarcity.world.gen;

import static org.assertj.core.api.Assertions.assertThat;

import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Position;
import com.pessimisticit.scarcity.world.model.WorldJson;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.SplittableRandom;
import java.util.stream.IntStream;
import java.util.stream.LongStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

/**
 * What an area of caves on any tessellation must be (#312), and a maze's (#422): every
 * tessellation's test extends this with the graph it makes, the generator, and the layout
 * {@link WorldGen} makes with both, from a seed.
 */
abstract class CaveAreaContract {

    static final double MOVER = 0.3;
    static final double W = 24.0;
    static final double H = 18.0;
    private static final double STAIRS = 0.5;
    /** Closer to an open cell than the biggest cell is wide: every point this near is in a cell touching it. */
    /**
     * The ring probed round an open cell's corner: 2 mm, or less where another vertex is nearer (a short Voronoi edge).
     */
    private static final double RING = 0.002;

    /** The tessellation, its draws taken from {@code chance}, as the layout's maker makes it. */
    abstract CellGraph graph(Chance chance);

    /** The generator the layout's maker uses. */
    abstract Generator generator();

    /** The layout {@link WorldGen} makes from {@code seed}. */
    abstract Layout layout(long seed);

    /** The most walls an area may have (#186: its size in JSON); tilings with smaller cells say more. */
    int maxWalls() {
        return 250;
    }

    /** The box the layout fills; {@link #layout} makes it this size. */
    double width() {
        return W;
    }

    double height() {
        return H;
    }

    static LongStream seeds() {
        return LongStream.range(0, 40);
    }

    /** The graph and the cave the layout's maker made, from the same seed. */
    record Made(CellGraph graph, Plan cave) {
    }

    Made made(long seed) {
        Chance chance = new Chance(new SplittableRandom(seed));
        CellGraph graph = graph(chance);
        return new Made(graph, generator().generate(graph, chance, MOVER + WorldGen.MARGIN));
    }

    @Test
    void theSameSeedGivesTheSameLayoutAndAnotherSeedAnother() {
        assertThat(layout(7)).isEqualTo(layout(7));
        assertThat(layout(7).walls()).isNotEqualTo(layout(8).walls());
    }

    @ParameterizedTest
    @MethodSource("seeds")
    void everyOpenCellIsReachableAndBorderCellsAreRock(long seed) {
        Made made = made(seed);
        BitSet open = made.cave().open();
        assertThat(new OpenCells(made.graph(), open).reachable(made.cave().up())).isEqualTo(open);
        assertThat(open.stream()).noneMatch(made.graph()::onBorder);
        assertThat(made.cave().down()).isNotEqualTo(made.cave().up());
    }

    /**
     * A disc of the mover's radius plus the margin can go from the stairs up to the stairs down:
     * over open cells whose centroid is that far from every wall, along lines between centroids
     * that stay that far (sampled every few centimetres), measured here against the walls
     * themselves and not with the generator's own {@link Navigation}.
     */
    @ParameterizedTest
    @MethodSource("seeds")
    void aDiscCanGoFromTheStairsUpToTheStairsDown(long seed) {
        Layout layout = layout(seed);
        double need = MOVER + WorldGen.MARGIN - 1e-9;
        List<List<Position>> cells = layout.openCells();
        int up = cellAt(cells, layout.up());
        int down = cellAt(cells, layout.down());
        // Cells that share an edge, found by its two vertices rather than by comparing every pair (#441).
        Map<List<Position>, List<Integer>> byEdge = new HashMap<>();
        for (int c = 0; c < cells.size(); c++) {
            List<Position> cell = cells.get(c);
            for (int k = 0; k < cell.size(); k++) {
                List<Position> side = edge(cell.get(k), cell.get((k + 1) % cell.size()));
                byEdge.computeIfAbsent(side, edgeList -> new ArrayList<>()).add(c);
            }
        }
        Buckets walls = new Buckets(layout.walls().stream().map(Entity::polygon).toList(), 1.0);
        boolean[] seen = new boolean[cells.size()];
        ArrayDeque<Integer> queue = new ArrayDeque<>(List.of(up));
        seen[up] = true;
        while (!queue.isEmpty()) {
            int cellIndex = queue.poll();
            List<Position> cell = cells.get(cellIndex);
            for (int k = 0; k < cell.size(); k++) {
                for (int b : byEdge.get(edge(cell.get(k), cell.get((k + 1) % cell.size())))) {
                    if (!seen[b] && roomAlong(walls,
                            VoronoiCells.centroid(cell), VoronoiCells.centroid(cells.get(b)), need)) {
                        seen[b] = true;
                        queue.add(b);
                    }
                }
            }
        }
        assertThat(seen[down]).as("a route for a disc of radius %s", need).isTrue();
    }

    /** Whoever lives there can go wherever the biggest that comes there can, so nobody waits in a nook. */
    @Test
    void everySpawnIsWhereTheDiscCanGo() {
        for (long seed = 0; seed < 300; seed++) {
            Made made = made(seed);
            BitSet reached = new Navigation(made.graph(), made.cave().open(), MOVER + WorldGen.MARGIN).regions()
                    .stream().filter(region -> region.get(made.cave().up())).findFirst().orElseThrow();
            assertThat(made.cave().spawns()).as("seed %d", seed).allMatch(reached::get);
        }
    }

    /** An edge as its two ends, in the same order from either cell. */
    private static List<Position> edge(Position first, Position second) {
        return first.x() < second.x() || first.x() == second.x() && first.y() <= second.y()
                ? List.of(first, second)
                : List.of(second, first);
    }

    private static int cellAt(List<List<Position>> cells, Position position) {
        return IntStream.range(0, cells.size())
                .filter(index -> WorldGenTest.inside(position, cells.get(index)))
                .findFirst()
                .orElseThrow();
    }

    private static boolean roomAlong(Buckets walls, Position from, Position to, double need) {
        for (int k = 0; k <= 20; k++) {
            Position sample = new Position(from.x() + (to.x() - from.x()) * k / 20.0,
                    from.y() + (to.y() - from.y()) * k / 20.0);
            if (walls.near(sample, need).stream().anyMatch(wall -> Geometry.distance(sample, wall) < need)) {
                return false;
            }
        }
        return true;
    }

    @ParameterizedTest
    @MethodSource("seeds")
    void wallsAreValidStoneWallsAndLeaveNoGap(long seed) {
        Layout layout = layout(seed);
        for (Entity wall : layout.walls()) {
            assertThat(wall.prototype()).isEqualTo("wall");
            assertThat(WorldJson.MODEL.fromJson(WorldJson.MODEL.toJson(wall), Entity.class)).isEqualTo(wall);
        }
        // Every point just round a corner of an open cell is in an open cell or a wall: no hole at a vertex.
        // (A grid of points near the open space, as for squares, doesn't work here: rock behind a
        // tiny edge between two walls is near an open cell but touches it only at a point.) The ring
        // stays inside the cells that meet at the corner: under half the way to any other vertex.
        // Only the cells, walls and vertices filed near each point are looked at (#441).
        CellGraph graph = made(seed).graph();
        Buckets vertices = new Buckets(graph.size() == 0 ? List.of()
                : allVertices(graph).stream().map(List::of).toList(), 1.0);
        Buckets open = new Buckets(layout.openCells(), 1.0);
        Buckets walls = new Buckets(layout.walls().stream().map(Entity::polygon).toList(), 1.0);
        for (Position corner : openVertices(layout)) {
            double ring = ring(corner, vertices);
            for (int k = 0; k < 16; k++) {
                // Off the axes: a sample along an edge is inside neither of its cells, to rounding.
                double angle = (k + 0.1) * Math.PI / 8;
                Position sample = new Position(corner.x() + ring * Math.cos(angle),
                        corner.y() + ring * Math.sin(angle));
                assertThat(covered(open, walls, sample)).as("%s round %s", sample, corner).isTrue();
            }
        }
        for (List<Position> cell : layout.openCells()) {
            // A point past the box's side is no hole: a sliver of a cell can be a few millimetres wide there.
            assertThat(outsideOfEveryEdge(cell).stream()
                    .filter(point -> point.x() >= 0 && point.x() <= width() && point.y() >= 0 && point.y() <= height())
                    .toList())
                    .as("just past an open cell's edge")
                    .allSatisfy(point -> assertThat(covered(open, walls, point)).isTrue());
            Position middle = VoronoiCells.centroid(cell);
            assertThat(layout.walls()).noneMatch(wall -> WorldGenTest.inside(middle, wall.polygon()));
        }
    }

    @ParameterizedTest
    @MethodSource("seeds")
    void everyWallIsOneCellThatTouchesTheOpenSpace(long seed) {
        Made made = made(seed);
        Layout layout = layout(seed);
        List<List<Position>> cells = IntStream.range(0, made.graph().size()).mapToObj(made.graph()::polygon).toList();
        Set<Position> openVertices = openVertices(layout);
        for (Entity wall : layout.walls()) {
            assertThat(cells).contains(wall.polygon());
            assertThat(wall.polygon()).anyMatch(openVertices::contains);
        }
        assertThat(layout.walls()).hasSizeBetween(30, maxWalls());
    }

    @ParameterizedTest
    @MethodSource("seeds")
    void theStairsAreClearOfEveryWall(long seed) {
        Layout layout = layout(seed);
        assertThat(layout.up()).isNotEqualTo(layout.down());
        for (Entity wall : layout.walls()) {
            assertThat(Geometry.distance(layout.up(), wall.polygon())).isGreaterThan(STAIRS);
            assertThat(Geometry.distance(layout.down(), wall.polygon())).isGreaterThan(STAIRS);
        }
        assertThat(layout.spawns()).isNotEmpty().doesNotContain(layout.up(), layout.down());
        assertStairsApart(layout, seed);
    }

    /** Whether the open space is tunnels, where the stairs' distance is measured along the way. */
    boolean tunnelled() {
        return false;
    }

    /** The stairs are far apart: more than 5 m, as the crow flies or, in {@link #tunnelled} areas, along the way. */
    private void assertStairsApart(Layout layout, long seed) {
        if (tunnelled()) {
            Made made = made(seed);
            int[] steps = new OpenCells(made.graph(), made.cave().open()).steps(made.cave().up());
            assertThat(steps[made.cave().down()] * WorldGen.cellSize(MOVER)).isGreaterThan(5.0);
        } else {
            assertThat(layout.up().distanceTo(layout.down())).isGreaterThan(5.0);
        }
    }

    /** A point 1 cm outside the middle of each edge of the convex, counter-clockwise polygon. */
    private static List<Position> outsideOfEveryEdge(List<Position> polygon) {
        return IntStream.range(0, polygon.size()).mapToObj(index -> {
            Position vertexA = polygon.get(index);
            Position vertexB = polygon.get((index + 1) % polygon.size());
            double len = vertexA.distanceTo(vertexB);
            return new Position((vertexA.x() + vertexB.x()) / 2 + 0.01 * (vertexB.y() - vertexA.y()) / len,
                    (vertexA.y() + vertexB.y()) / 2 - 0.01 * (vertexB.x() - vertexA.x()) / len);
        }).toList();
    }

    private static boolean covered(Buckets open, Buckets walls, Position position) {
        return open.near(position, 0.0).stream().anyMatch(cell -> WorldGenTest.inside(position, cell))
                || walls.near(position, 0.0).stream().anyMatch(wall -> WorldGenTest.inside(position, wall));
    }

    private static List<Position> allVertices(CellGraph graph) {
        return IntStream.range(0, graph.size())
                .boxed()
                .flatMap(cell -> graph.polygon(cell).stream())
                .distinct()
                .toList();
    }

    /** Only vertices within 2.5 rings can make it smaller, so only those near the corner are looked at. */
    private static double ring(Position corner, Buckets vertices) {
        double nearest = vertices.near(corner, 2.5 * RING).stream()
                .map(List::getFirst)
                .filter(vertex -> !vertex.equals(corner))
                .mapToDouble(corner::distanceTo)
                .min()
                .orElse(Double.POSITIVE_INFINITY);
        return Math.min(RING, nearest / 2.5);
    }

    private static Set<Position> openVertices(Layout layout) {
        Set<Position> vertices = new HashSet<>();
        layout.openCells().forEach(vertices::addAll);
        return vertices;
    }
}
