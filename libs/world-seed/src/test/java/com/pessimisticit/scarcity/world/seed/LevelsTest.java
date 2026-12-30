package com.pessimisticit.scarcity.world.seed;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.assertj.core.api.Assertions.within;

import com.pessimisticit.scarcity.world.gen.Chance;
import com.pessimisticit.scarcity.world.model.Attributes;
import com.pessimisticit.scarcity.world.model.Cell;
import com.pessimisticit.scarcity.world.model.Draws;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Floor;
import com.pessimisticit.scarcity.world.model.GameSeed;
import com.pessimisticit.scarcity.world.model.Item;
import com.pessimisticit.scarcity.world.model.Material;
import com.pessimisticit.scarcity.world.model.MaterialPatterns;
import com.pessimisticit.scarcity.world.model.Materials;
import com.pessimisticit.scarcity.world.model.Position;
import com.pessimisticit.scarcity.world.model.Prototypes;
import com.pessimisticit.scarcity.world.model.Scenery;
import com.pessimisticit.scarcity.world.model.Stairs;
import com.pessimisticit.scarcity.world.model.Stash;
import com.pessimisticit.scarcity.world.model.item.Armour;
import com.pessimisticit.scarcity.world.model.item.Equippable;
import com.pessimisticit.scarcity.world.model.item.Shield;
import com.pessimisticit.scarcity.world.model.item.Weapon;
import com.pessimisticit.scarcity.world.model.rules.Dungeon;
import com.pessimisticit.scarcity.world.model.rules.DungeonBranch;
import com.pessimisticit.scarcity.world.model.rules.SpawnTable;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.SplittableRandom;
import java.util.function.ToDoubleFunction;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import org.assertj.core.api.InstanceOfAssertFactories;
import org.junit.jupiter.api.Test;

/** Generated dive levels (#311): what world-gen lays out, with the stairs, the mobs and the diver placed in it. */
class LevelsTest {

    private static final double DIVER = DiveGame.diver().radius();
    /**
     * Levels about a fifth of the full ranges' mean area, for tests of placement, the log or the
     * draws rather than of size (#441, #442): a level's cost grows faster than its area, and the
     * stairs and spawns are most crowded here.
     */
    private static final LevelShape.Ranges SMALL = new LevelShape.Ranges(20.0, 30.0, 15.0, 22.0, 1.0, 1.3);

    @Test
    void theDiverIsNoWiderThanTheCorridorsAreMadeFor() {
        assertThat(DIVER).isLessThanOrEqualTo(Levels.PASSER_RADIUS);
    }

    @Test
    void nothingStartsInsideOrTouchingAWall() {
        // Small levels (#442): placing the stairs and the mobs doesn't depend on a level's size,
        // and full-size levels made this the slowest test in the module.
        for (int seed = 0; seed < 200; seed++) {
            Levels.Level level = new Levels(SMALL, SpawnTable.of(SpawnTable.DUNGEON))
                    .make(seed % 16, new SplittableRandom(seed));
            assertClear(level, level.up(), DIVER, "the diver on the stairs up, seed " + seed);
            assertClear(level, level.stairsDown().getFirst().position(), 0.0, "the stairs down, seed " + seed);
            List<Entity> bodies = new ArrayList<>(List.of(DiveGame.diver(level)));
            for (Inhabitant mob : level.mobs()) {
                Entity body = mob.creature();
                assertClear(level, body.position(), body.radius(), "the " + body.name() + ", seed " + seed);
                assertThat(bodies).as("the " + body.name() + " clear of the others, seed " + seed).allSatisfy(other ->
                        assertThat(body.position().distanceTo(other.position()))
                                .isGreaterThan(body.radius() + other.radius()));
                bodies.add(body);
            }
            assertThat(level.walls()).allSatisfy(wall -> assertThat(wall.prototype()).isEqualTo("wall"));
        }
    }

    @Test
    void aDrunkardsWalkLevelHoldsItsMobsAndStairsWhereItsBiggestCreatureCanGo() {
        int made = 0;
        for (int seed = 0; made < 40; seed++) {
            String way = Levels.STRATEGIES.get(
                    new Draws(new SplittableRandom(seed)).categorical(Levels.STRATEGY_WEIGHTS).value());
            if (!way.equals("voronoi-drunkards-walk")) {
                continue;
            }
            Levels.Level level = new Levels(made % 4 == 0 ? LevelShape.Ranges.FULL : SMALL,
                    SpawnTable.of(SpawnTable.DUNGEON)).make(made % 16, new SplittableRandom(seed));
            Set<Cell> reached = reached(level, level.passage());
            assertThat(reached).as("the stairs down, seed " + seed)
                    .contains(cellAt(level, level.stairsDown().getFirst().position()));
            assertThat(level.mobs()).as("mobs, seed " + seed).isNotEmpty().allSatisfy(mob ->
                    assertThat(reached).contains(cellAt(level, mob.creature().position())));
            made++;
        }
    }

    /**
     * The cells a creature of {@code radius} can go to from the stairs up, by the rule controllers plan with
     * (docs/areas.md, "Cells").
     */
    private static Set<Cell> reached(Levels.Level level, double radius) {
        return reached(level, radius, Set.of());
    }

    /** Those of {@link #reached(Levels.Level, double)} it can go to without entering one of {@code shut}. */
    private static Set<Cell> reached(Levels.Level level, double radius, Set<Cell> shut) {
        Map<String, Cell> cells = new HashMap<>();
        level.cells().forEach(cell -> cells.put(cell.id(), cell));
        Cell up = cellAt(level, level.up());
        Set<Cell> reached = new HashSet<>(Set.of(up));
        Deque<Cell> queue = new ArrayDeque<>(Set.of(up));
        while (!queue.isEmpty()) {
            for (Cell.Neighbour neighbour : queue.poll().neighbours()) {
                if (neighbour.width() != null && neighbour.width() >= 2 * radius) {
                    Cell next = cells.get(neighbour.cell());
                    if (next.clearance() >= radius && !shut.contains(next) && reached.add(next)) {
                        queue.add(next);
                    }
                }
            }
        }
        return reached;
    }

    /** The open cell {@code position} is in. */
    private static Cell cellAt(Levels.Level level, Position position) {
        return OpenFloor.at(level.cells().stream().filter(cell -> cell.kind().open()).toList(), position);
    }

    @Test
    void everyStrategysFindsLieWhereACharacterCanGoClearOfStairsWallsAndEachOther() {
        Map<String, Integer> made = new HashMap<>();
        for (int seed = 0; made.size() < Levels.STRATEGIES.size() || Collections.min(made.values()) < 10; seed++) {
            String way = Levels.STRATEGIES.get(
                    new Draws(new SplittableRandom(seed)).categorical(Levels.STRATEGY_WEIGHTS).value());
            if (made.merge(way, 1, Integer::sum) > 10) {
                continue;
            }
            Levels.Level level = new Levels(SMALL, SpawnTable.of(SpawnTable.DUNGEON))
                    .make(seed % 16, new SplittableRandom(seed));
            String which = way + ", seed " + seed;
            Set<Cell> reached = reached(level, Levels.PASSER_RADIUS);
            assertThat(level.finds()).as(which).isNotEmpty();
            List<Entity> others = new ArrayList<>(List.of(level.stairsUp().getFirst(), level.stairsDown().getFirst()));
            for (FilledStash find : level.finds()) {
                Entity stash = find.stash();
                assertThat(reached).as(which).contains(cellAt(level, stash.position()));
                assertClear(level, stash.position(), stash.radius(), "a find, " + which);
                assertThat(others).as(which)
                        .allSatisfy(other -> assertThat(stash.position().distanceTo(other.position()))
                                .isGreaterThan(stash.radius() + other.radius()));
                assertThat(stash.mass()).isEqualTo(find.items().getFirst().mass());
                others.add(stash);
            }
        }
    }

    @Test
    void aStatueStandsInNobodysWayAndEverythingElseIsAMarkOffTheWalls() {
        Map<String, Integer> made = new HashMap<>();
        for (int seed = 0; seed < 60; seed++) {
            Levels.Level level = new Levels(SMALL, SpawnTable.of(SpawnTable.DUNGEON))
                    .make(seed % 17, new SplittableRandom(seed));
            String which = "seed " + seed;
            Set<Cell> reached = reached(level, Levels.PASSER_RADIUS);
            Set<Cell> shut = new HashSet<>();
            for (Entity piece : level.scenery()) {
                made.merge(piece.prototype(), 1, Integer::sum);
                double radius = ((Scenery) piece).mounted() ? 0.0 : piece.radius();
                assertClear(level, piece.position(), radius * 0.999, piece.prototype() + ", " + which);
                if (!piece.overlap()) {
                    level.cells().stream().filter(cell -> cell.kind().open()
                            && cell.distanceTo(piece.position()) <= piece.radius() + Levels.PASSER_RADIUS + 0.05)
                            .forEach(shut::add);
                }
            }
            Set<Cell> left = reached(level, Levels.PASSER_RADIUS, shut);
            reached.removeAll(shut);
            assertThat(left).as(which).containsAll(reached);
            Stream.of(level.stairsUp(), level.stairsDown()).flatMap(List::stream)
                    .forEach(stairs -> assertThat(shut).as(which).doesNotContain(cellAt(level, stairs.position())));
            level.finds().forEach(find ->
                    assertThat(left).as(which).contains(cellAt(level, find.stash().position())));
        }
        DungeonBranch branch = SpawnTable.of(SpawnTable.DUNGEON).dungeonBranch();
        assertThat(made).containsOnlyKeys(Stream.of(branch.scenery(), branch.marks()).map(Map::values)
                .flatMap(Collection::stream).flatMap(List::stream).toArray(String[]::new));
    }

    @Test
    void nothingShowsTheTilingByLyingOnTheMiddlesOfItsCells() {
        int all = 0;
        int centred = 0;
        for (int seed = 0; seed < 20; seed++) {
            Levels.Level level = new Levels(SMALL, SpawnTable.of(SpawnTable.DUNGEON))
                    .make(seed % 16, new SplittableRandom(seed));
            List<Entity> lying = Stream.of(level.stairsUp(), level.stairsDown(), level.scenery(),
                    level.finds().stream().map(FilledStash::stash).toList()).<Entity>flatMap(List::stream).toList();
            all += lying.size();
            centred += (int) lying.stream().filter(entity -> cellAt(level, entity.position()).position()
                    .distanceTo(entity.position()) < 0.02).count();
        }
        // A stairs or a find goes there when there is no other room in its cell.
        assertThat((double) centred / all).isLessThan(0.03);
    }

    @Test
    void theMainDungeonIsMostlyDarkGroundBetweenRoughRock() {
        int rough = 0;
        int dark = 0;
        for (int seed = 0; seed < 100; seed++) {
            Levels.Level level = new Levels(SMALL, SpawnTable.of(SpawnTable.DUNGEON))
                    .make(seed % 16, new SplittableRandom(seed));
            rough += level.material().name().startsWith("rough-") ? 1 : 0;
            dark += Set.of(Floor.ROCK, Floor.SOIL).contains(level.floor()) ? 1 : 0;
        }
        assertThat(rough).isBetween(70, 95);
        assertThat(dark).isBetween(55, 85);
    }

    @Test
    void theBottomHasThePrizeInReachInsteadOfStairsDown() {
        DungeonBranch branch = SpawnTable.of(SpawnTable.DUNGEON).dungeonBranch();
        for (int seed = 0; seed < 20; seed++) {
            Levels.Level level = new Levels(SMALL, SpawnTable.of(SpawnTable.DUNGEON))
                    .make(16, 2, List.of(), List.of(), new SplittableRandom(seed));
            String which = "seed " + seed;
            assertThat(level.stairsDown()).as(which).isEmpty();
            assertThat(level.stairsUp()).as(which).hasSize(2);
            List<FilledStash> prizes = level.finds().stream()
                    .filter(find -> ((Stash) find.stash()).prize() != null).toList();
            assertThat(prizes).as(which).singleElement().satisfies(find -> {
                assertThat(find.items()).extracting(Item::prototype).containsExactly(branch.prize());
                assertThat(((Stash) find.stash()).prize()).isEqualTo(find.items().getFirst().id());
                assertThat(reached(level, Levels.PASSER_RADIUS)).contains(cellAt(level, find.stash().position()));
            });
        }
    }

    @Test
    void aLevelHasFindsByItsArea() {
        LevelShape.Ranges large = new LevelShape.Ranges(40.0, 42.0, 30.0, 32.0, 1.0, 1.3);
        LevelShape.Ranges small = new LevelShape.Ranges(20.0, 21.0, 15.0, 16.0, 1.0, 1.3);
        double perFind = SpawnTable.of(SpawnTable.DUNGEON).dungeonBranch().squareMetresPerFind();
        assertThat(meanFinds(large)).isCloseTo(41.0 * 31.0 / perFind, within(0.5));
        assertThat(meanFinds(small)).as("at least one").isCloseTo(1.0, within(0.5));
    }

    /** The finds of a level of {@code ranges}, on average over 40. */
    private static double meanFinds(LevelShape.Ranges ranges) {
        return IntStream.range(0, 40).map(seed -> new Levels(ranges, SpawnTable.of(SpawnTable.DUNGEON))
                .make(0, new SplittableRandom(seed)).finds().size()).average().orElseThrow();
    }

    @Test
    void aMainDungeonLevelHasAtLeastItsBranchsFloorAndATooSmallRangeStillMakesOne() {
        double least = SpawnTable.of(SpawnTable.DUNGEON).dungeonBranch().minFloorArea();
        for (int seed = 0; seed < 60; seed++) {
            Levels.Level level = Levels.mainDungeon().make(seed % 5, new SplittableRandom(seed));
            assertThat(Levels.floorArea(level.cells())).as("floor, seed " + seed).isGreaterThanOrEqualTo(least);
        }
        LevelShape.Ranges tiny = new LevelShape.Ranges(10.0, 11.0, 10.0, 11.0, 1.0, 1.1);
        Levels.Level level = new Levels(tiny, SpawnTable.of(SpawnTable.DUNGEON)).make(0, new SplittableRandom(1));
        assertThat(Levels.floorArea(level.cells())).isPositive().isLessThan(least);
    }

    @Test
    void aMainDungeonLevelHasAStairsUpForEachThatLeadsToItAndTwoToFiveDownAllApartAndInReach() {
        Set<Integer> downs = new HashSet<>();
        for (int seed = 0; seed < 80; seed++) {
            int ups = 1 + seed % 5;
            Levels.Level level = Levels.mainDungeon().make(1 + seed % 15, ups, List.of(), List.of(),
                    new SplittableRandom(seed));
            String which = "seed " + seed;
            assertThat(level.stairsUp()).as(which).hasSize(ups);
            assertThat(level.stairsDown().size()).as(which).isBetween(2, 5);
            downs.add(level.stairsDown().size());
            Set<Cell> reached = reached(level, level.passage());
            List<Stairs> all = Stream.concat(level.stairsUp().stream(), level.stairsDown().stream()).toList();
            for (Stairs stairs : all) {
                assertThat(reached).as(which).contains(cellAt(level, stairs.position()));
                assertThat(all).as(which).filteredOn(other -> other != stairs).allSatisfy(other ->
                        assertThat(other.position().distanceTo(stairs.position())).isGreaterThan(1.0));
            }
            assertThat(level.stairsDown()).as(which)
                    .allMatch(stairs -> stairs.leadsTo().equals("Dungeon " + (level.depth() + 1)));
            assertThat(level.area().name()).isEqualTo("Dungeon " + level.depth());
        }
        assertThat(downs).containsExactlyInAnyOrder(2, 3, 4, 5);
    }

    @Test
    void aFloorWithEntrancesHasOneToEachWingBesideItsStairsFurtherDown() {
        List<DungeonBranch> wings = List.of(branch("graveyard"), branch("orc barracks"));
        for (int seed = 0; seed < 20; seed++) {
            Levels.Level level = Levels.mainDungeon().make(4, 3, wings, List.of(), new SplittableRandom(seed));
            assertThat(level.stairsDown()).as("seed " + seed).filteredOn(stairs -> stairs.branch() != null)
                    .extracting(Stairs::branch, Stairs::leadsTo).containsExactly(
                            tuple("graveyard", "Graveyard"), tuple("orc barracks", "Orc barracks"));
            assertThat(level.stairsDown()).as("seed " + seed).filteredOn(stairs -> stairs.branch() == null)
                    .isNotEmpty().allMatch(stairs -> stairs.leadsTo().equals("Dungeon 5"));
        }
    }

    private static DungeonBranch branch(String name) {
        return SpawnTable.of(name).dungeonBranch();
    }

    @Test
    void whatAFloorIsPromisedLiesThere() {
        for (int seed = 0; seed < 20; seed++) {
            Levels.Level level = new Levels(SMALL, SpawnTable.of(SpawnTable.DUNGEON)).make(1, 1, List.of(),
                    SpawnTable.of(SpawnTable.DUNGEON).dungeonBranch().promises(), new SplittableRandom(seed));
            assertThat(level.finds()).flatExtracting(FilledStash::items).as("seed " + seed)
                    .anyMatch(item -> item instanceof Weapon weapon && weapon.enchantment() != null)
                    .anyMatch(item -> (item instanceof Armour || item instanceof Shield)
                            && ((Equippable) item).enchantment() != null);
        }
    }

    @Test
    void aWingIsMadeOfItsThemeAndHasItsHoardAtItsBottom() {
        for (SpawnTable wing : Dungeon.standard().wings()) {
            DungeonBranch theme = wing.dungeonBranch();
            for (int seed = 0; seed < 6; seed++) {
                Levels.Level level = new Levels(SMALL, wing).make(12, 1, List.of(), List.of(),
                        new SplittableRandom(seed));
                String which = theme.name() + ", seed " + seed;
                assertThat(theme.walls()).as(which).contains(level.material().name());
                assertThat(theme.floors()).as(which).contains(level.floor());
                assertThat(level.area().branch()).as(which).isEqualTo(theme.name());
                assertThat(level.stairsDown()).as(which).isEmpty();
                assertThat(level.finds()).as(which).filteredOn(find -> find.items().size() == theme.hoard())
                        .singleElement().satisfies(hoard -> assertThat(reached(level, Levels.PASSER_RADIUS))
                                .contains(cellAt(level, hoard.stash().position())));
            }
        }
    }

    @Test
    void mobsStartAwayFromEveryStairsUp() {
        long near = 0;
        int all = 0;
        for (int seed = 0; seed < 30; seed++) {
            Levels.Level level = Levels.mainDungeon().make(3, 4, List.of(), List.of(), new SplittableRandom(seed));
            near += level.mobs().stream().filter(mob -> level.stairsUp().stream().anyMatch(stairs ->
                    stairs.position().distanceTo(mob.creature().position()) < Population.ARRIVAL_CLEAR)).count();
            all += level.mobs().size();
        }
        assertThat((double) near / all).as("only where a small level has no other room").isLessThan(0.05);
    }

    @Test
    void theFirstFloorIsExtraLargeWithTheMobsOfAnOrdinaryOne() {
        List<Levels.Level> first = fortyAt(0);
        List<Levels.Level> ordinary = fortyAt(3);
        ToDoubleFunction<Levels.Level> box = level -> level.width() * level.height();
        assertThat(mean(first, box)).isGreaterThan(1.3 * mean(ordinary, box));
        double mobs = mean(ordinary, level -> level.mobs().size());
        assertThat(mean(first, level -> level.mobs().size())).isCloseTo(mobs, within(0.2 * mobs));
    }

    private static List<Levels.Level> fortyAt(int depth) {
        return IntStream.range(0, 40)
                .mapToObj(seed -> Levels.mainDungeon().make(depth, new SplittableRandom(seed))).toList();
    }

    private static double mean(List<Levels.Level> levels, ToDoubleFunction<Levels.Level> value) {
        return levels.stream().mapToDouble(value).average().orElseThrow();
    }

    @Test
    void aLevelIsAFunctionOfItsDraws() {
        Levels.Level first = Levels.mainDungeon().make(3, new SplittableRandom(7));
        Levels.Level second = Levels.mainDungeon().make(3, new SplittableRandom(7));

        assertThat(first.walls()).usingRecursiveFieldByFieldElementComparator().isEqualTo(second.walls());
        assertThat(first.up()).isEqualTo(second.up());
        assertThat(first.mobs()).usingRecursiveComparison().isEqualTo(second.mobs());
        assertThat(first.material()).isEqualTo(second.material());
        assertThat(first.finds()).usingRecursiveComparison().isEqualTo(second.finds());
    }

    @Test
    void theStrategyIsDrawnAndTheLogNamesTheTessellationAndGeneratorWithTheirParameters() {
        Set<Object> seen = new HashSet<>();
        for (int seed = 0; seed < 40; seed++) {
            Levels.Level level = new Levels(SMALL, Mice.TABLE).make(0, new SplittableRandom(seed));
            String way = Levels.STRATEGIES.get(
                    new Draws(new SplittableRandom(seed)).categorical(Levels.STRATEGY_WEIGHTS).value());
            seen.add(way);
            assertThat(level.tessellation().get("type"))
                    .isEqualTo(way.replace("-maze", "").replace("-drunkards-walk", ""));
            String generatorType = generatorType(way);
            assertThat(level.generator().get("type"))
                    .isEqualTo(generatorType);
            assertThat(level.tessellation().get("params")).asInstanceOf(InstanceOfAssertFactories.MAP).isNotEmpty();
            assertThat(level.generator().get("params")).asInstanceOf(InstanceOfAssertFactories.MAP).isNotEmpty();
        }
        assertThat(seen).containsExactlyInAnyOrder("squares", "voronoi", "penrose", "hexagons", "rhombille",
                "squares-maze", "rhombille-maze", "voronoi-drunkards-walk");
    }

    @Test
    void aVoronoiLevelDrawsItsRelaxationRoundsAndTheLogShowsThem() {
        Set<Object> rounds = new HashSet<>();
        for (int seed = 0; seed < 60; seed++) {
            Levels.Level level = new Levels(SMALL, Mice.TABLE).make(0, new SplittableRandom(seed));
            Map<?, ?> params = (Map<?, ?>) level.tessellation().get("params");
            if (!"voronoi".equals(level.tessellation().get("type"))) {
                assertThat(params.containsKey("relaxations")).isFalse();
                continue;
            }
            assertThat((int) params.get("relaxations")).isBetween(0, Levels.RELAXATION_WEIGHTS.size() - 1);
            rounds.add(params.get("relaxations"));
        }
        assertThat(rounds).as("rounds seen over 60 seeds").hasSizeGreaterThan(2);
    }

    @Test
    void theMouseIsVariedAroundItsPrototype() {
        Entity prototype = Prototypes.standard().get("mouse");
        for (int seed = 0; seed < 50; seed++) {
            Entity mouse = new Levels(SMALL, Mice.TABLE).make(0, new SplittableRandom(seed)).mobs().getFirst()
                    .creature();
            assertVaried(mouse.radius(), prototype.radius());
            assertVaried(mouse.mass(), prototype.mass());
            assertVaried(mouse.speed(), prototype.speed());
            assertThat(mouse.faction()).isEqualTo("vermin");
            Attributes attributes = mouse.attributes();
            Attributes base = prototype.attributes();
            assertVaried(attributes.level(), base.level());
            assertVaried(attributes.strength(), base.strength());
            assertVaried(attributes.dexterity(), base.dexterity());
            assertVaried(attributes.intelligence(), base.intelligence());
        }
    }

    /** {@code value} is drawn about {@code mean} as {@code Draws.vary} draws: in (0, 2 mean), and not the mean. */
    private static void assertVaried(double value, double mean) {
        assertThat(value).isPositive().isLessThan(2 * mean).isNotEqualTo(mean);
    }

    @Test
    void theWallsAreOfTheDrawnMaterialAndWeighTheirAreaOfItThreeMetresTall() {
        Set<String> seen = new HashSet<>();
        for (int seed = 0; seed < 60; seed++) {
            Levels.Level level = new Levels(SMALL, Mice.TABLE).make(0, new SplittableRandom(seed));
            SplittableRandom rng = new SplittableRandom(seed);
            new Draws(rng).categorical(Levels.STRATEGY_WEIGHTS);
            Material material = new Chance(rng).wallMaterial(List.of());
            assertThat(level.material()).isEqualTo(material);
            seen.add(material.name());
            WallOutlines wallOutlines = new WallOutlines(level);
            for (Entity wall : level.walls()) {
                // The walls on the level's edge are bedrock (#387): LevelOutlineTest.
                Material made = Materials.BEDROCK.equals(wall.material()) ? Materials.standard().get(Materials.BEDROCK)
                        : material;
                assertThat(wall.material()).isEqualTo(made.name());
                assertThat(wall.name()).isEqualTo(made.name().replace('-', ' ') + " wall");
                assertThat(wall.mass()).isCloseTo(made.density() * area(wallOutlines.of(wall)) * 3.0, within(1e-3));
            }
        }
        assertThat(seen).hasSizeGreaterThan(4).contains("granite");
    }

    @Test
    void theStairsMassesAreVariedAroundThePrototypes() {
        for (int seed = 0; seed < 30; seed++) {
            Levels.Level level = new Levels(SMALL, Mice.TABLE).make(1, new SplittableRandom(seed));
            assertVaried(level.stairsUp().getFirst().mass(), Prototypes.standard().get("stairs-up").mass());
            assertVaried(level.stairsDown().getFirst().mass(), Prototypes.standard().get("stairs-down").mass());
            assertThat(level.stairsUp().getFirst().position()).isEqualTo(level.up());
        }
    }

    @Test
    void theDiveGamesPatternsComeFromItsSeedAndNotFromItsFirstLevel() {
        GameSeed seed = new GameSeed(5L, "abc123");
        Map<String, String> patterns = new DiveGame("abc123").game(seed).materialPatterns().byMaterial();
        Levels.Level level = Levels.mainDungeon().make(0, new SplittableRandom(5));

        assertThat(patterns).containsOnlyKeys(Materials.standard().all().stream().filter(Material::drawable)
                .map(Material::name).toList())
                .isEqualTo(MaterialPatterns.drawn(5L).patterns().byMaterial());
        assertThat(new DiveGame("abc123").game(seed).seed()).isEqualTo(seed);
        assertThat(level.material()).as("the level's first draws are its own")
                .isEqualTo(Levels.mainDungeon().make(0, new SplittableRandom(5)).material());
    }

    @Test
    void theHandMadeRoomsMiceStayAtThePrototypesValues() {
        for (int i = 0; i < 3; i++) {
            assertThat(TestArea.standard().mouse(i).radius()).isEqualTo(0.04);
            assertThat(TestArea.standard().mouse(i).mass()).isEqualTo(20.0);
            assertThat(TestArea.standard().mouse(i).speed()).isEqualTo(0.5);
        }
    }

    private static void assertClear(Levels.Level level, Position position, double radius, String what) {
        WallOutlines wallOutlines = new WallOutlines(level);
        for (Entity wall : level.walls()) {
            assertThat(distance(position, wallOutlines.of(wall))).as(what).isGreaterThan(radius);
        }
    }

    /** The area of a counter-clockwise polygon (the shoelace formula). */
    private static double area(List<Position> vertices) {
        double twice = 0.0;
        for (int i = 0; i < vertices.size(); i++) {
            Position current = vertices.get(i);
            Position next = vertices.get((i + 1) % vertices.size());
            twice += current.x() * next.y() - next.x() * current.y();
        }
        return twice / 2.0;
    }

    /** From {@code position} to the convex, counter-clockwise polygon {@code vertices}: 0 inside it. */
    private static double distance(Position position, List<Position> vertices) {
        boolean inside = true;
        double nearest = Double.POSITIVE_INFINITY;
        for (int i = 0; i < vertices.size(); i++) {
            Position current = vertices.get(i);
            Position next = vertices.get((i + 1) % vertices.size());
            double ex = next.x() - current.x();
            double ey = next.y() - current.y();
            inside &= ex * (position.y() - current.y()) - ey * (position.x() - current.x()) >= 0.0;
            double tParam = Math.clamp(
                    ((position.x() - current.x()) * ex + (position.y() - current.y()) * ey) / (ex * ex + ey * ey),
                    0.0, 1.0);
            nearest = Math.min(nearest, Math.hypot(
                    position.x() - current.x() - tParam * ex, position.y() - current.y() - tParam * ey));
        }
        return inside ? 0.0 : nearest;
    }
    /** Decides the generator type from the tessellation strategy. */
    private static String generatorType(String way) {
        if (way.endsWith("-maze")) {
            return "maze";
        }
        if (way.endsWith("-drunkards-walk")) {
            return "drunkards-walk";
        }
        if (way.equals("squares")) {
            return "rooms-and-corridors";
        }
        return "cave";
    }
}
