package com.pessimisticit.scarcity.world.seed;

import static org.assertj.core.api.Assertions.assertThat;

import com.pessimisticit.scarcity.world.gen.Outline;
import com.pessimisticit.scarcity.world.model.Cell;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Materials;
import com.pessimisticit.scarcity.world.model.Position;
import com.pessimisticit.scarcity.world.seed.GeneratedAreas.GeneratedArea;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.SplittableRandom;
import java.util.stream.LongStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

/**
 * An area's outline (#387): a regular polygon stretched to its box (four sides: the box) or a star in it, and the
 * bedrock walls on its edge.
 */
class AreaOutlineTest {

    private static final AreaShape.Ranges SMALL = new AreaShape.Ranges(20.0, 30.0, 15.0, 22.0, 1.0, 1.3);

    static LongStream seeds() {
        return LongStream.range(0, 60);
    }

    private static GeneratedArea generated(long seed) {
        return new GeneratedAreas(SMALL, Mice.TABLE).make(0, new SplittableRandom(seed));
    }

    @ParameterizedTest
    @MethodSource("seeds")
    void theWallsOnTheEdgeAreBedrockAndTheRestTheAreasMaterial(long seed) {
        GeneratedArea generated = generated(seed);
        Set<List<Position>> edge = edgePolygons(generated.cells());
        assertThat(generated.walls()).isNotEmpty();
        WallOutlines wallOutlines = new WallOutlines(generated);
        for (Entity wall : generated.walls()) {
            String expected = edge.contains(wallOutlines.of(wall)) ? Materials.BEDROCK : generated.material().name();
            assertThat(wall.material()).as("wall at %s", wall.position()).isEqualTo(expected);
        }
        assertThat(generated.material().name()).isNotEqualTo(Materials.BEDROCK);
    }

    @Test
    void mostAreasShowTheirEdge() {
        // An area whose open cells all keep off its edge has no bedrock wall; most reach it.
        long showing = seeds().filter(seed -> generated(seed).walls().stream()
                .anyMatch(wall -> Materials.BEDROCK.equals(wall.material()))).count();
        assertThat(showing).isGreaterThan(seeds().count() / 2);
    }

    @Test
    void areasComeInPolygonsAndStarsAndTheLogSaysWhich() {
        Map<Object, Integer> seen = new HashMap<>();
        for (long seed = 0; seed < 60; seed++) {
            GeneratedArea generated = generated(seed);
            Object type = generated.outline().get("type");
            seen.merge(type, 1, Integer::sum);
            assertThat(generated.outline().get("params")).isEqualTo(
                    "star".equals(type) ? Outline.Star.DEFAULT.params() : Outline.Polygon.DEFAULT.params());
        }
        assertThat(seen.keySet()).containsExactlyInAnyOrder("polygon", "star");
    }

    @Test
    void aTriangleAreaIsAboutHalfItsBox() {
        // The least covered polygon area is a triangle; any polygon of more sides covers more of its box.
        double least = LongStream.range(0, 200).mapToObj(AreaOutlineTest::generated)
                .filter(generated -> "polygon".equals(generated.outline().get("type")))
                .mapToDouble(generated -> generated.cells().stream().mapToDouble(cell -> area(cell.polygon())).sum()
                        / (generated.width() * generated.height()))
                .min().orElseThrow();
        assertThat(least).isBetween(0.35, 0.6);
    }

    @Test
    void aStarAreaIsNotItsBox() {
        for (long seed = 0; seed < 60; seed++) {
            GeneratedArea generated = generated(seed);
            if ("star".equals(generated.outline().get("type"))) {
                double area = generated.cells().stream().mapToDouble(cell -> area(cell.polygon())).sum();
                assertThat(area).isLessThan(0.8 * generated.width() * generated.height());
                return;
            }
        }
        throw new AssertionError("no star area in 60 seeds");
    }

    /** The polygons of cells with an edge no other cell shares. */
    private static Set<List<Position>> edgePolygons(List<Cell> cells) {
        Map<List<Position>, Integer> holders = new HashMap<>();
        for (Cell cell : cells) {
            for (List<Position> e : edges(cell.polygon())) {
                holders.merge(e, 1, Integer::sum);
            }
        }
        Set<List<Position>> edge = new HashSet<>();
        for (Cell cell : cells) {
            if (edges(cell.polygon()).stream().anyMatch(polygonEdge -> holders.get(polygonEdge) == 1)) {
                edge.add(cell.polygon());
            }
        }
        return edge;
    }

    /** Each edge with its ends in a fixed order, so both cells holding it give the same key. */
    private static List<List<Position>> edges(List<Position> polygon) {
        List<List<Position>> edges = new ArrayList<>();
        for (int i = 0; i < polygon.size(); i++) {
            Position current = polygon.get(i);
            Position next = polygon.get((i + 1) % polygon.size());
            boolean aFirst = current.x() < next.x() || current.x() == next.x() && current.y() < next.y();
            edges.add(aFirst ? List.of(current, next) : List.of(next, current));
        }
        return edges;
    }

    private static double area(List<Position> polygon) {
        double twice = 0.0;
        for (int i = 0; i < polygon.size(); i++) {
            Position current = polygon.get(i);
            Position next = polygon.get((i + 1) % polygon.size());
            twice += current.x() * next.y() - next.x() * current.y();
        }
        return twice / 2;
    }
}
