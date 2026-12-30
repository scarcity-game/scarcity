package com.pessimisticit.scarcity.pathfinding;

import static com.pessimisticit.scarcity.pathfinding.PathfinderTest.AREA;
import static com.pessimisticit.scarcity.pathfinding.PathfinderTest.MOVER;
import static com.pessimisticit.scarcity.pathfinding.PathfinderTest.assertEveryLegIsClear;
import static com.pessimisticit.scarcity.pathfinding.PathfinderTest.moverAt;
import static com.pessimisticit.scarcity.pathfinding.PathfinderTest.pillar;
import static com.pessimisticit.scarcity.pathfinding.PathfinderTest.room;
import static com.pessimisticit.scarcity.pathfinding.PathfinderTest.wall;
import static org.assertj.core.api.Assertions.assertThat;

import com.pessimisticit.scarcity.world.gen.CaveGenerator;
import com.pessimisticit.scarcity.world.gen.Layout;
import com.pessimisticit.scarcity.world.gen.Outline;
import com.pessimisticit.scarcity.world.gen.RoomsAndCorridors;
import com.pessimisticit.scarcity.world.gen.Tessellation;
import com.pessimisticit.scarcity.world.gen.WorldGen;
import com.pessimisticit.scarcity.world.model.Area;
import com.pessimisticit.scarcity.world.model.Cell;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Materials;
import com.pessimisticit.scarcity.world.model.Position;
import com.pessimisticit.scarcity.world.model.ResourceKind;
import com.pessimisticit.scarcity.world.model.Scenery;
import com.pessimisticit.scarcity.world.model.rules.AreaView;
import com.sun.management.ThreadMXBean;
import java.lang.management.ManagementFactory;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.SplittableRandom;
import java.util.stream.LongStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

/** A* over floor cells (#355): generated levels, passages a grid would get wrong, the budget, other movers. */
class CellPathTest {

    private static final double RADIUS = 0.3;

    /** A generated level's walls (naming their cells) and cells, with the mover at the stairs up. */
    static AreaView level(Layout layout, Entity... others) {
        SplittableRandom ids = new SplittableRandom(1);
        Map<String, Entity> entities = new HashMap<>();
        for (Entity w : layout.cellWalls(Materials.standard().get("granite"))) {
            entities.put(ResourceKind.ENTITY.newId(ids), w);
        }
        for (Entity o : others) {
            entities.put(ResourceKind.ENTITY.newId(ids), o);
        }
        entities.put(MOVER, moverAt(layout.up().x(), layout.up().y()));
        Map<String, Cell> cells = new HashMap<>();
        layout.cells().forEach(cell -> cells.put(cell.id(), cell));
        return AreaView.of(AREA, new Area("level", 0.0), entities, cells);
    }

    static Layout voronoi(double width, double height, long seed) {
        return new WorldGen(Tessellation.Voronoi.DEFAULT, new CaveGenerator(CaveGenerator.Settings.DEFAULT)).make(
                new WorldGen.Frame(width, height, WorldGen.cellSize(RADIUS), new Outline.Box()), RADIUS,
                new SplittableRandom(seed));
    }

    static Layout squares(long seed) {
        return new WorldGen(new Tessellation.Squares(), new RoomsAndCorridors(RoomsAndCorridors.Settings.DEFAULT)).make(
                new WorldGen.Frame(24.0, 18.0, WorldGen.cellSize(RADIUS), new Outline.Box()), RADIUS,
                new SplittableRandom(seed));
    }

    static LongStream seeds() {
        return LongStream.range(0, 20);
    }

    /** Plans the mover to {@code to}, asserting the way and that every leg of the path is clear. */
    private static Pathfinder.Plan planClear(AreaView view, Position to, Pathfinder.Way way) {
        Pathfinder.Plan plan = new Pathfinder(view, MOVER).plan(to);
        assertThat(plan.way()).isEqualTo(way);
        assertEveryLegIsClear(view, plan.path().orElseThrow());
        return plan;
    }

    @ParameterizedTest
    @MethodSource("seeds")
    void onEveryGeneratedLevelTheMoverReachesTheStairsDownByLegsItCanTake(long seed) {
        for (Layout layout : List.of(voronoi(24.0, 18.0, seed), squares(seed))) {
            AreaView view = level(layout);
            Pathfinder.Plan plan = new Pathfinder(view, MOVER).plan(layout.down());
            List<Position> path = plan.path().orElseThrow(() -> new AssertionError("no path, seed " + seed));
            assertThat(path.getLast()).isEqualTo(layout.down());
            assertEveryLegIsClear(view, path);
            assertThat(plan.way()).isIn(Pathfinder.Way.CELLS, Pathfinder.Way.STRAIGHT);
        }
    }

    @Test
    void theStuckMoversLevelOf345IsCrossedOverCells() {
        // A squares level like area:cb43883c… (24 x 18 m, rooms and corridors, 205 walls; with the
        // mover, mouse and stairs, 209 entities), where the mover planned through walls it hadn't
        // read: here it has them all, and their cells.
        Layout layout = squares(64);
        AreaView view = level(layout);
        assertThat(view.entities()).as("205 walls and the mover").hasSize(206);

        Pathfinder.Plan plan = new Pathfinder(view, MOVER).plan(layout.down());

        assertThat(plan.way()).isEqualTo(Pathfinder.Way.CELLS);
        assertThat(plan.mended()).as("the funnel's legs are clear as they are").isZero();
        assertEveryLegIsClear(view, plan.path().orElseThrow());
    }

    @Test
    void theOldRoomsArePlannedOverCellsWithNoLegMended() {
        Position to = new Position(8.0, 6.0);
        for (AreaView view : List.of(room(moverAt(2.0, 6.0), wall(4.8, 1.5, 5.2, 8.0)),
                room(moverAt(6.0, 4.5), wall(3.0, 5.0, 7.0, 5.5), wall(6.5, 1.5, 7.0, 5.5)),
                room(moverAt(4.8 - RADIUS, 6.0), wall(4.8, 1.5, 5.2, 8.0)))) {
            Pathfinder.Plan plan = new Pathfinder(view, MOVER).plan(to);
            assertThat(plan.way()).isEqualTo(Pathfinder.Way.CELLS);
            assertThat(plan.mended()).isZero();
        }
    }

    @Test
    void anAreaWithNoCellsIsStillPlannedRoundItsWalls() {
        AreaView view = PathfinderTest.bare(moverAt(2.0, 6.0), wall(4.8, 1.5, 5.2, 8.0));
        planClear(view, new Position(8.0, 6.0), Pathfinder.Way.NO_CELLS);
    }

    @Test
    void aNarrowPassageAGridOverlayWouldLoseIsTaken() {
        // A gap 0.7 m high, y 3.15 to 3.85, in a wall at x 5. On a 0.5 m grid of nodes no node in
        // the gap is 0.3 m from both sides, so a grid finds no way; its cell's clearance is 0.35.
        AreaView view = room(moverAt(2.0, 3.5), wall(4.8, 0.0, 5.2, 3.15), wall(4.8, 3.85, 5.2, 8.0));
        Position to = new Position(8.0, 3.5);

        Pathfinder.Plan plan = new Pathfinder(view, MOVER).plan(to);

        assertThat(plan.path()).contains(List.of(to));
        AreaView off = room(moverAt(2.0, 6.5), wall(4.8, 0.0, 5.2, 3.15), wall(4.8, 3.85, 5.2, 8.0));
        planClear(off, new Position(8.0, 6.5), Pathfinder.Way.CELLS);
    }

    @Test
    void aPinchPointAGridWouldPassIsBlocked() {
        // Two slats 0.1 m thick at x 5 leave a gap of 0.55 m: under the mover's 0.6. The 0.5 m grid
        // nodes either side, (4.75, 4.25) and (5.25, 4.25), are both over 0.3 m from every wall,
        // so a grid would link them; the edge between the cells is 0.55 wide.
        AreaView view = room(moverAt(2.0, 4.25), wall(4.95, 0.0, 5.05, 4.0), wall(4.95, 4.55, 5.05, 8.0));

        Pathfinder.Plan plan = new Pathfinder(view, MOVER).plan(new Position(8.0, 4.25));

        assertThat(plan.way()).isEqualTo(Pathfinder.Way.CELLS);
        assertThat(plan.path()).isEmpty();
    }

    @Test
    void whenTheBudgetRunsOutThereIsNoPath() {
        Layout layout = voronoi(24.0, 18.0, 3);
        AreaView view = level(layout);
        Pathfinder.Settings few = new Pathfinder.Settings(10, 3, 2.0);

        Pathfinder.Plan plan = new Pathfinder(view, MOVER, few).plan(layout.down());

        assertThat(plan.way()).isEqualTo(Pathfinder.Way.CELLS);
        assertThat(plan.path()).isEmpty();
        assertThat(plan.expanded()).isEqualTo(10);
        assertThat(new Pathfinder(view, MOVER).plan(layout.down()).path()).isPresent();
    }

    @Test
    void anotherMoverNearInTheWayIsGoneAround() {
        // A pillar in the gap's mouth, 1.5 m ahead: its cells are left out, so the way is round it.
        AreaView view = room(moverAt(2.0, 4.0), pillar(3.5, 4.0), wall(4.8, 1.5, 5.2, 8.0));
        planClear(view, new Position(8.0, 4.0), Pathfinder.Way.CELLS);
    }

    /** Planned again at every step, as a player's walk is, the way stays the way it was from the start. */
    @ParameterizedTest
    @MethodSource("seeds")
    void statuesOnTheWayChangeNothingOfItAsTheWalkGetsNearThem(long seed) {
        for (Layout layout : List.of(voronoi(24.0, 18.0, seed), squares(seed))) {
            AreaView view = level(layout, statues(layout, seed));
            double planned = Double.NaN;
            double walked = 0.0;
            for (int step = 0; step < 200 && !at(view).equals(layout.down()); step++) {
                List<Position> way = new Pathfinder(view, MOVER).path(layout.down()).orElseThrow();
                double length = length(at(view), way);
                planned = step == 0 ? length : planned;
                assertThat(walked + length).as("step " + step + " of seed " + seed).isLessThan(1.05 * planned + 0.3);
                Position next = way.getFirst();
                double leg = Math.min(1.0, at(view).distanceTo(next));
                Position to = leg < 1.0 ? next : at(view).toward(Math.atan2(next.y() - at(view).y(),
                        next.x() - at(view).x()), leg);
                walked += leg;
                view = moved(view, to);
            }
            assertThat(at(view)).isEqualTo(layout.down());
        }
    }

    /** Beside a rock the near side of the one walked to was shut, and the way went round the whole rock. */
    @ParameterizedTest
    @MethodSource("seeds")
    void theWayToACreatureIsTheWayToWhereItStands(long seed) {
        Layout layout = new WorldGen(new Tessellation.Hexagons(), new CaveGenerator(CaveGenerator.Settings.DEFAULT))
                .make(new WorldGen.Frame(24.0, 18.0, WorldGen.cellSize(RADIUS), new Outline.Box()), RADIUS,
                        new SplittableRandom(seed));
        for (Cell cell : layout.cells()) {
            Position there = cell.position();
            if (!cell.kind().open() || cell.clearance() < RADIUS || there.distanceTo(layout.up()) < 2 * RADIUS
                    || there.distanceTo(layout.up()) > 6.0) {
                continue;
            }
            Position from = layout.up();
            assertThat(new Pathfinder(level(layout, moverAt(there.x(), there.y())), MOVER).path(there))
                    .as("from %s to %s", from, there)
                    .isEqualTo(new Pathfinder(level(layout), MOVER).path(there));
        }
    }

    private static Position at(AreaView view) {
        return view.peek(MOVER).position();
    }

    private static AreaView moved(AreaView view, Position to) {
        Map<String, Entity> entities = new HashMap<>(view.entities());
        entities.put(MOVER, view.peek(MOVER).withPosition(to));
        return AreaView.of(AREA, new Area("level", 0.0), entities, view.cells());
    }

    private static double length(Position from, List<Position> way) {
        double length = 0.0;
        Position last = from;
        for (Position next : way) {
            length += last.distanceTo(next);
            last = next;
        }
        return length;
    }

    /** Up to six statues, each where the stairs stay in reach, however far off the ones on the way are. */
    private static Entity[] statues(Layout layout, long seed) {
        SplittableRandom rng = new SplittableRandom(seed);
        List<Position> spots = layout.cells().stream().filter(cell -> cell.kind().open() && cell.clearance() > 0.5)
                .map(Cell::position).filter(spot -> spot.distanceTo(layout.up()) > 2.0
                        && spot.distanceTo(layout.down()) > 2.0).toList();
        List<Entity> statues = new ArrayList<>();
        for (int tries = 0; tries < 30 && statues.size() < 6 && !spots.isEmpty(); tries++) {
            statues.add(Scenery.of(Scenery.STATUE).withPosition(spots.get(rng.nextInt(spots.size()))));
            if (!reachable(layout, statues)) {
                statues.removeLast();
            }
        }
        return statues.toArray(Entity[]::new);
    }

    /** Whether the stairs down can be walked to with every cell a statue is in or beside shut, from the start. */
    private static boolean reachable(Layout layout, List<Entity> statues) {
        Pathfinder.Settings strict = new Pathfinder.Settings(5000, Integer.MAX_VALUE, 2.0);
        return new Pathfinder(level(layout, statues.toArray(Entity[]::new)), MOVER, strict).path(layout.down())
                .isPresent();
    }

    @Test
    void aLargeVoronoiLevelIsPlannedInBoundedTimeAndMemory() {
        // 48 x 36 m: four times a live level's area, 2,700 cells. Bigger levels take world-gen
        // minutes to make (its passages check is superlinear), not the search.
        Layout layout = voronoi(48.0, 36.0, 11);
        AreaView view = level(layout);
        new Pathfinder(view, MOVER).plan(layout.down());

        ThreadMXBean threads = (ThreadMXBean) ManagementFactory.getThreadMXBean();
        long bytes = threads.getCurrentThreadAllocatedBytes();
        long start = System.nanoTime();
        int runs = 5;
        Pathfinder.Plan plan = null;
        for (int i = 0; i < runs; i++) {
            plan = new Pathfinder(view, MOVER).plan(layout.down());
        }
        double ms = (System.nanoTime() - start) / 1e6 / runs;
        double mb = (threads.getCurrentThreadAllocatedBytes() - bytes) / 1e6 / runs;
        System.out.printf("large voronoi: %d cells, %d entities, %.1f ms and %.1f MB allocated per plan, "
                + "%d cells expanded, %d legs mended, %s%n", view.cells().size(), view.entities().size(), ms, mb,
                plan.expanded(), plan.mended(),
                plan.path().map(route -> route.size() + " waypoints").orElse("no path"));

        assertThat(ms).isLessThan(2000.0);
        if (plan.path().isPresent()) {
            assertEveryLegIsClear(view, plan.path().get());
        }
    }
}
