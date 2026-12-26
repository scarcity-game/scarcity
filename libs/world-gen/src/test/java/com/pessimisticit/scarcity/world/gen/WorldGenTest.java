package com.pessimisticit.scarcity.world.gen;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Position;
import com.pessimisticit.scarcity.world.model.WorldJson;
import java.util.BitSet;
import java.util.List;
import java.util.SplittableRandom;
import java.util.stream.LongStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

class WorldGenTest {

    /** The diver's radius: the largest entity that must pass. */
    private static final double DIVER = 0.3;
    private static final double STAIRS = 0.5;
    /** Less than a cell: every point this close to an open cell is in a cell that touches it. */
    private static final double NEAR = 0.75;

    private static Layout layout(long seed) {
        return new WorldGen(new Tessellation.Squares(), new RoomsAndCorridors(RoomsAndCorridors.Settings.DEFAULT))
                .make(Frames.box(24.0, 18.0, DIVER), DIVER, new SplittableRandom(seed));
    }

    static LongStream seeds() {
        return LongStream.range(0, 40);
    }

    @Test
    void theCellSizeComesFromTheLargestPasser() {
        assertThat(WorldGen.cellSize(DIVER)).isEqualTo(0.8);
        assertThat(WorldGen.cellSize(0.45)).isCloseTo(1.2, within(1e-12));
        assertThat(WorldGen.cellSize(0.01)).isEqualTo(WorldGen.MIN_CELL);
    }

    @Test
    void theSameSeedGivesTheSameLayoutAndAnotherSeedAnother() {
        assertThat(layout(7)).isEqualTo(layout(7));
        assertThat(layout(7).walls()).isNotEqualTo(layout(8).walls());
    }

    @ParameterizedTest
    @MethodSource("seeds")
    void everyOpenCellIsReachableFromTheFirstRoom(long seed) {
        SquareGrid grid = new SquareGrid(30, 22, 0.8);
        RoomsAndCorridors.Rooms plan = new RoomsAndCorridors(RoomsAndCorridors.Settings.DEFAULT)
                .rooms(grid, new Chance(new SplittableRandom(seed)));
        BitSet open = plan.open();
        assertThat(new OpenCells(grid, open).reachable(plan.rooms().getFirst().centre())).isEqualTo(open);
        assertThat(open.stream()).noneMatch(grid::onBorder);
    }

    @ParameterizedTest
    @MethodSource("seeds")
    void wallsAreValidStoneWallsAndLeaveNoGap(long seed) {
        Layout layout = layout(seed);
        for (Entity wall : layout.walls()) {
            assertThat(wall.prototype()).isEqualTo("wall");
            assertThat(WorldJson.MODEL.fromJson(WorldJson.MODEL.toJson(wall), Entity.class)).isEqualTo(wall);
        }
        // Every point near the open space is in an open cell or inside a wall: the walls enclose it.
        // Only the cells and walls filed near each point are looked at (#441).
        Buckets open = new Buckets(layout.openCells(), 1.0);
        Buckets walls = new Buckets(layout.walls().stream().map(Entity::polygon).toList(), 1.0);
        for (double x = 0.05; x < 24.0; x += 0.1) {
            for (double y = 0.05; y < 17.6; y += 0.1) {
                Position point = new Position(x, y);
                List<List<Position>> near = open.near(point, NEAR);
                if (near.stream().anyMatch(cell -> inside(point, cell))
                        || near.stream().noneMatch(cell -> distance(point, cell) < NEAR)) {
                    continue;
                }
                assertThat(walls.near(point, 0.0)).as("%s is covered", point).anyMatch(wall -> inside(point, wall));
            }
        }
        // And no open cell is under a wall.
        for (List<Position> cell : layout.openCells()) {
            Position middle = centre(cell);
            assertThat(layout.walls()).noneMatch(wall -> inside(middle, wall.polygon()));
        }
    }

    @ParameterizedTest
    @MethodSource("seeds")
    void theStairsAreClearOfEveryWall(long seed) {
        Layout layout = layout(seed);
        assertThat(layout.up()).isNotEqualTo(layout.down());
        for (Entity wall : layout.walls()) {
            assertThat(distance(layout.up(), wall.polygon())).isGreaterThan(STAIRS);
            assertThat(distance(layout.down(), wall.polygon())).isGreaterThan(STAIRS);
        }
        assertThat(layout.spawns()).isNotEmpty().doesNotContain(layout.up(), layout.down());
    }

    @ParameterizedTest
    @MethodSource("seeds")
    void everyWallIsOneCellThatTouchesTheOpenSpace(long seed) {
        Layout layout = layout(seed);
        double cell = WorldGen.cellSize(DIVER);
        for (Entity wall : layout.walls()) {
            // A wall is no bigger than a cell, so its shape doesn't tell how far the rock goes.
            assertThat(wall.polygon()).hasSize(4);
            assertThat(wall.polygon().get(2).x() - wall.polygon().get(0).x()).isCloseTo(cell, within(1e-9));
            assertThat(wall.polygon().get(2).y() - wall.polygon().get(0).y()).isCloseTo(cell, within(1e-9));
            assertThat(layout.openCells()).anyMatch(openCell -> openCell.stream().anyMatch(wall.polygon()::contains));
        }
        // #186: a level is one batch when it is made, a reload for subscribers; keep it bounded.
        assertThat(layout.walls()).hasSizeBetween(10, 400);
    }

    /** Whether {@code point} is in the closed convex, counter-clockwise polygon. */
    static boolean inside(Position point, List<Position> polygon) {
        for (int i = 0; i < polygon.size(); i++) {
            Position vertexA = polygon.get(i);
            Position vertexB = polygon.get((i + 1) % polygon.size());
            if ((vertexB.x() - vertexA.x()) * (point.y() - vertexA.y())
                    - (vertexB.y() - vertexA.y()) * (point.x() - vertexA.x()) < 0.0) {
                return false;
            }
        }
        return true;
    }

    private static Position centre(List<Position> polygon) {
        double x = 0.0;
        double y = 0.0;
        for (Position v : polygon) {
            x += v.x();
            y += v.y();
        }
        return new Position(x / polygon.size(), y / polygon.size());
    }

    /** The distance from {@code position} to an axis-aligned rectangle; 0 inside it. */
    private static double distance(Position position, List<Position> rectangle) {
        double x0 = rectangle.stream().mapToDouble(Position::x).min().orElseThrow();
        double x1 = rectangle.stream().mapToDouble(Position::x).max().orElseThrow();
        double y0 = rectangle.stream().mapToDouble(Position::y).min().orElseThrow();
        double y1 = rectangle.stream().mapToDouble(Position::y).max().orElseThrow();
        double dx = Math.max(Math.max(x0 - position.x(), 0.0), position.x() - x1);
        double dy = Math.max(Math.max(y0 - position.y(), 0.0), position.y() - y1);
        return Math.hypot(dx, dy);
    }
}
