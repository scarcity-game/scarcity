package com.pessimisticit.scarcity.world.gen;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import com.pessimisticit.scarcity.world.model.Position;
import com.pessimisticit.scarcity.world.model.Prototypes;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.SplittableRandom;
import java.util.stream.IntStream;
import java.util.stream.LongStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

class VoronoiGraphTest {

    private static final double W = 24.0;
    private static final double H = 18.0;

    static VoronoiGraph graph(long seed, int sites, int relaxations) {
        return new VoronoiGraph(W, H, sites, relaxations, new Chance(new SplittableRandom(seed)));
    }

    static LongStream seeds() {
        return LongStream.range(0, 40);
    }

    @Test
    void theSameSeedGivesTheSameCells() {
        VoronoiGraph graphA = graph(5, 200, 2);
        VoronoiGraph graphB = graph(5, 200, 2);
        assertThat(IntStream.range(0, graphA.size()).mapToObj(graphA::polygon).toList())
                .isEqualTo(IntStream.range(0, graphB.size()).mapToObj(graphB::polygon).toList());
        assertThat(graph(6, 200, 2).polygon(0)).isNotEqualTo(graphA.polygon(0));
    }

    @ParameterizedTest
    @MethodSource("seeds")
    void everyCellIsAValidConvexPolygonInsideTheBox(long seed) {
        VoronoiGraph voronoiGraph = graph(seed, Tessellation.Voronoi.sites(W, H, WorldGen.cellSize(0.3)), 3);
        for (int c = 0; c < voronoiGraph.size(); c++) {
            // A wall refuses a polygon that isn't 3+ distinct vertices, convex and counter-clockwise.
            assertThat(Prototypes.standard().get("wall").withPolygon(voronoiGraph.polygon(c))).isNotNull();
            assertThat(voronoiGraph.polygon(c)).allSatisfy(vertex -> {
                assertThat(vertex.x()).isBetween(0.0, W);
                assertThat(vertex.y()).isBetween(0.0, H);
            });
        }
    }

    @ParameterizedTest
    @MethodSource("seeds")
    void theCellsFillTheBoxAndNeighboursShareEqualVertices(long seed) {
        VoronoiGraph voronoiGraph = graph(seed, Tessellation.Voronoi.sites(W, H, WorldGen.cellSize(0.3)), 3);
        double area = IntStream.range(0, voronoiGraph.size())
                .mapToDouble(cellIndex -> area(voronoiGraph.polygon(cellIndex)))
                .sum();
        assertThat(area).isCloseTo(W * H, within(0.05));
        for (int c = 0; c < voronoiGraph.size(); c++) {
            Set<Position> mine = new HashSet<>(voronoiGraph.polygon(c));
            assertThat(voronoiGraph.neighbours(c)).doesNotHaveDuplicates().doesNotContain(c);
            for (int n : voronoiGraph.neighbours(c)) {
                // Exactly equal Positions, not merely close: OpenCells compares them with equals.
                long shared = voronoiGraph.polygon(n).stream().filter(mine::contains).count();
                assertThat(shared).as("cells %d and %d", c, n).isEqualTo(2);
                assertThat(voronoiGraph.neighbours(n)).contains(c);
            }
            // A cell with fewer neighbours than edges has an edge on the box.
            assertThat(voronoiGraph.onBorder(c))
                    .isEqualTo(voronoiGraph.neighbours(c).size() < voronoiGraph.polygon(c).size());
        }
        assertThat(voronoiGraph.minEdge()).isGreaterThan(0.0);
    }

    @Test
    void borderCellsAreTheOnesTouchingTheBox() {
        VoronoiGraph voronoiGraph = graph(1, 150, 2);
        for (int c = 0; c < voronoiGraph.size(); c++) {
            boolean touches = voronoiGraph.polygon(c).stream()
                    .anyMatch(vertex -> vertex.x() == 0.0 || vertex.y() == 0.0 || vertex.x() == W || vertex.y() == H);
            assertThat(voronoiGraph.onBorder(c)).as("cell %d", c).isEqualTo(touches);
        }
    }

    @Test
    void theNumberOfSitesComesFromTheCellSize() {
        // Mean cell area W * H / sites = cellSize^2.
        assertThat(Tessellation.Voronoi.sites(W, H, WorldGen.cellSize(0.3))).isEqualTo(675);
        assertThat(Tessellation.Voronoi.sites(W, H, WorldGen.cellSize(0.6))).isEqualTo(169);
    }

    @Test
    void moreRelaxationMakesTheCellsMoreEven() {
        double previous = Double.POSITIVE_INFINITY;
        for (int rounds : new int[] {0, 1, 3, 8}) {
            double spread = 0.0;
            for (long seed = 0; seed < 5; seed++) {
                spread += spread(graph(seed, 300, rounds));
            }
            assertThat(spread).as("spread of cell areas after %d rounds", rounds).isLessThan(previous);
            previous = spread;
        }
    }

    /** The standard deviation of the cells' areas. */
    private static double spread(VoronoiGraph graph) {
        double[] areas = IntStream.range(0, graph.size())
                .mapToDouble(cellIndex -> area(graph.polygon(cellIndex)))
                .toArray();
        double mean = Arrays.stream(areas).average().orElseThrow();
        return Math.sqrt(Arrays.stream(areas)
                .map(cellArea -> (cellArea - mean) * (cellArea - mean))
                .average()
                .orElseThrow());
    }

    static double area(List<Position> polygon) {
        double twice = 0.0;
        for (int i = 0; i < polygon.size(); i++) {
            Position firstVertex = polygon.get(i);
            Position secondVertex = polygon.get((i + 1) % polygon.size());
            twice += firstVertex.x() * secondVertex.y() - secondVertex.x() * firstVertex.y();
        }
        return twice / 2.0;
    }
}
