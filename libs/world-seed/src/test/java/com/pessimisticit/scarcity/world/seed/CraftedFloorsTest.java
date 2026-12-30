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
import com.pessimisticit.scarcity.world.seed.GeneratedAreas.GeneratedArea;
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

/** The crafted floors as areas (#1642): what a game makes behind their entrances. */
class CraftedFloorsTest {

    private static final double SAME = 1e-6;

    private static GeneratedArea make(SpawnTable crafted, int depth, int seed) {
        return new GeneratedAreas(AreaShape.Ranges.FULL, crafted).make(depth, 1, List.of(), List.of(),
                new SplittableRandom(seed));
    }

    private static List<List<Position>> outlines(GeneratedArea generated) {
        return generated.walls().stream().map(new WallOutlines(generated)::of).toList();
    }

    @ParameterizedTest
    @MethodSource("crafted")
    void isTheSamePlaceInEveryGameWhereverItIsEntered(SpawnTable crafted) {
        GeneratedArea first = make(crafted, 5, 0);
        for (int seed = 1; seed < 6; seed++) {
            GeneratedArea generated = make(crafted, 5 + seed % 4, seed);
            assertThat(generated.cells()).extracting(Cell::polygon, Cell::kind).containsExactlyInAnyOrderElementsOf(
                    first.cells().stream().map(cell -> tuple(cell.polygon(), cell.kind())).toList());
            assertThat(outlines(generated)).containsExactlyInAnyOrderElementsOf(outlines(first));
            assertThat(generated.mobs()).extracting(mob -> mob.creature().name(), mob -> mob.creature().position())
                    .containsExactlyElementsOf(first.mobs().stream().map(mob ->
                            tuple(mob.creature().name(), mob.creature().position())).toList());
            assertThat(generated.finds()).extracting(find -> find.stash().position()).containsExactlyElementsOf(
                    first.finds().stream().map(find -> find.stash().position()).toList());
            assertThat(generated.scenery()).extracting(Entity::prototype, Entity::position).containsExactlyElementsOf(
                    first.scenery().stream().map(piece -> tuple(piece.prototype(), piece.position())).toList());
            assertThat(generated.cells()).as("its own cells").extracting(Cell::id)
                    .doesNotContainAnyElementsOf(first.cells().stream().map(Cell::id).toList());
        }
    }

    @ParameterizedTest
    @MethodSource("crafted")
    void hasAllThatIsOnItsPlanAndOneWayOut(SpawnTable crafted) {
        FloorPlan plan = crafted.dungeonBranch().plan();
        GeneratedArea generated = make(crafted, 6, 1);
        assertThat(generated.area().name()).isEqualToIgnoringCase(crafted.dungeonBranch().name());
        assertThat(generated.stairsUp()).hasSize(1);
        assertThat(generated.stairsDown()).isEmpty();
        assertThat(generated.mobs()).hasSameSizeAs(plan.all(FloorPlan.Mob.class));
        assertThat(generated.finds()).hasSameSizeAs(plan.all(FloorPlan.Lying.class));
        assertThat(generated.scenery()).hasSameSizeAs(plan.all(FloorPlan.Furniture.class));
        assertThat(Stream.of(generated.stairsUp(), generated.mobs().stream().map(Inhabitant::creature).toList(),
                generated.finds().stream().map(FilledStash::stash).toList(), generated.scenery())
                .flatMap(List::stream).map(Entity::position)).as("no two in one place").doesNotHaveDuplicates();
    }

    /** By the rule a way is planned with: round the solid scenery, and for a mob to the stairs too. */
    @ParameterizedTest
    @MethodSource("crafted")
    void aCharacterGetsToEverythingAndEveryMobToTheCharacter(SpawnTable crafted) {
        for (int seed = 0; seed < 25; seed++) {
            GeneratedArea generated = make(crafted, 6, seed);
            Set<String> reached = reached(generated, GeneratedAreas.PASSER_RADIUS);
            assertThat(generated.finds()).allMatch(
                    find -> reached.contains(cellAt(generated, find.stash().position()).id()));
            assertThat(generated.mobs()).allSatisfy(mob -> assertThat(reached(generated, mob.creature().radius()))
                    .as(mob.creature().name()).contains(cellAt(generated, mob.creature().position()).id()));
        }
    }

    /** Where a mover of {@code radius} gets to from the stairs. */
    private static Set<String> reached(GeneratedArea generated, double radius) {
        Set<String> shut = generated.scenery().stream().filter(piece -> !piece.overlap())
                .flatMap(piece -> generated.cells().stream().filter(cell -> cell.kind().open()
                        && cell.distanceTo(piece.position()) <= piece.radius() + radius))
                .map(Cell::id).collect(Collectors.toSet());
        Map<String, Cell> cells = generated.cells().stream().collect(Collectors.toMap(Cell::id, cell -> cell));
        Deque<Cell> queue = new ArrayDeque<>(List.of(cellAt(generated, generated.up())));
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

    private static Cell cellAt(GeneratedArea generated, Position middle) {
        return generated.cells().stream().filter(cell -> cell.position().distanceTo(middle) < SAME).findFirst()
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
            GeneratedArea generated = GeneratedAreas.mainDungeon().make(4, 3, all, List.of(),
                    new SplittableRandom(seed));
            assertThat(generated.stairsDown().stream().map(Stairs::branch).distinct()).as("seed " + seed)
                    .contains(all.stream().map(DungeonBranch::name).toArray(String[]::new)).contains((String) null);
        }
    }
}
