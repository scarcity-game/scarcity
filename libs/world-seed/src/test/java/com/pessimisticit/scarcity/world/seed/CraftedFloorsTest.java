package com.pessimisticit.scarcity.world.seed;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import com.pessimisticit.scarcity.world.model.Cell;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Position;
import com.pessimisticit.scarcity.world.model.Stairs;
import com.pessimisticit.scarcity.world.model.rules.Dungeon;
import com.pessimisticit.scarcity.world.model.rules.DungeonBranch;
import com.pessimisticit.scarcity.world.model.rules.FloorPlan;
import com.pessimisticit.scarcity.world.model.rules.SpawnTable;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.SplittableRandom;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

/** The crafted floors as levels (#1642): what a game makes behind their entrances. */
class CraftedFloorsTest {

    private static final double SAME = 1e-6;

    private static Levels.Level make(SpawnTable crafted, int depth, int seed) {
        return new Levels(LevelShape.Ranges.FULL, crafted).make(depth, 1, List.of(), List.of(),
                new SplittableRandom(seed));
    }

    private static List<List<Position>> outlines(Levels.Level level) {
        return level.walls().stream().map(new WallOutlines(level)::of).toList();
    }

    @ParameterizedTest
    @MethodSource("crafted")
    void isTheSamePlaceInEveryGameWhereverItIsEntered(SpawnTable crafted) {
        Levels.Level first = make(crafted, 5, 0);
        for (int seed = 1; seed < 6; seed++) {
            Levels.Level level = make(crafted, 5 + seed % 4, seed);
            assertThat(level.cells()).extracting(Cell::polygon, Cell::kind).containsExactlyInAnyOrderElementsOf(
                    first.cells().stream().map(cell -> tuple(cell.polygon(), cell.kind())).toList());
            assertThat(outlines(level)).containsExactlyInAnyOrderElementsOf(outlines(first));
            assertThat(level.mobs()).extracting(mob -> mob.creature().name(), mob -> mob.creature().position())
                    .containsExactlyElementsOf(first.mobs().stream().map(mob ->
                            tuple(mob.creature().name(), mob.creature().position())).toList());
            assertThat(level.finds()).extracting(find -> find.stash().position()).containsExactlyElementsOf(
                    first.finds().stream().map(find -> find.stash().position()).toList());
            assertThat(level.scenery()).extracting(Entity::prototype, Entity::position).containsExactlyElementsOf(
                    first.scenery().stream().map(piece -> tuple(piece.prototype(), piece.position())).toList());
            assertThat(level.cells()).as("its own cells").extracting(Cell::id)
                    .doesNotContainAnyElementsOf(first.cells().stream().map(Cell::id).toList());
        }
    }

    @ParameterizedTest
    @MethodSource("crafted")
    void hasAllThatIsOnItsPlanAndOneWayOut(SpawnTable crafted) {
        FloorPlan plan = crafted.dungeonBranch().plan();
        Levels.Level level = make(crafted, 6, 1);
        assertThat(level.area().name()).isEqualToIgnoringCase(crafted.dungeonBranch().name());
        assertThat(level.stairsUp()).hasSize(1);
        assertThat(level.stairsDown()).isEmpty();
        assertThat(level.mobs()).hasSameSizeAs(plan.all(FloorPlan.Mob.class));
        assertThat(level.finds()).hasSameSizeAs(plan.all(FloorPlan.Lying.class));
        assertThat(level.scenery()).hasSameSizeAs(plan.all(FloorPlan.Furniture.class));
        assertThat(Stream.of(level.stairsUp(), level.mobs().stream().map(Inhabitant::creature).toList(),
                level.finds().stream().map(FilledStash::stash).toList(), level.scenery())
                .flatMap(List::stream).map(Entity::position)).as("no two in one place").doesNotHaveDuplicates();
    }

    /** By the rule a way is planned with: round the solid scenery, and for a mob to the stairs too. */
    @ParameterizedTest
    @MethodSource("crafted")
    void aCharacterGetsToEverythingAndEveryMobToTheCharacter(SpawnTable crafted) {
        for (int seed = 0; seed < 25; seed++) {
            Levels.Level level = make(crafted, 6, seed);
            Set<String> reached = reached(level, Levels.PASSER_RADIUS);
            assertThat(level.finds()).allMatch(find -> reached.contains(cellAt(level, find.stash().position()).id()));
            assertThat(level.mobs()).allSatisfy(mob -> assertThat(reached(level, mob.creature().radius()))
                    .as(mob.creature().name()).contains(cellAt(level, mob.creature().position()).id()));
        }
    }

    /** Where a mover of {@code radius} gets to from the stairs. */
    private static Set<String> reached(Levels.Level level, double radius) {
        Set<String> shut = level.scenery().stream().filter(piece -> !piece.overlap())
                .flatMap(piece -> level.cells().stream().filter(cell -> cell.kind().open()
                        && cell.distanceTo(piece.position()) <= piece.radius() + radius))
                .map(Cell::id).collect(Collectors.toSet());
        Map<String, Cell> cells = level.cells().stream().collect(Collectors.toMap(Cell::id, cell -> cell));
        Deque<Cell> queue = new ArrayDeque<>(List.of(cellAt(level, level.up())));
        Set<String> reached = new HashSet<>(Set.of(queue.getFirst().id()));
        while (!queue.isEmpty()) {
            for (Cell.Neighbour neighbour : queue.remove().neighbours()) {
                if (neighbour.width() != null && neighbour.width() >= 2 * radius && !shut.contains(neighbour.cell())
                        && cells.get(neighbour.cell()).clearance() >= radius && reached.add(neighbour.cell())) {
                    queue.add(cells.get(neighbour.cell()));
                }
            }
        }
        return reached;
    }

    private static Cell cellAt(Levels.Level level, Position middle) {
        return level.cells().stream().filter(cell -> cell.position().distanceTo(middle) < SAME).findFirst()
                .orElseThrow();
    }

    static List<SpawnTable> crafted() {
        return Dungeon.standard().crafted();
    }

    @Test
    void theFourthFloorHasRoomForItsWingsAndACraftedFloor() {
        Dungeon dungeon = Dungeon.standard();
        List<DungeonBranch> all = Stream.concat(dungeon.wings().stream().limit(2), dungeon.crafted().stream().limit(1))
                .map(SpawnTable::dungeonBranch).toList();
        for (int seed = 0; seed < 25; seed++) {
            Levels.Level level = Levels.mainDungeon().make(4, 3, all, List.of(), new SplittableRandom(seed));
            assertThat(level.stairsDown().stream().map(Stairs::branch).distinct()).as("seed " + seed)
                    .contains(all.stream().map(DungeonBranch::name).toArray(String[]::new)).contains((String) null);
        }
    }
}
