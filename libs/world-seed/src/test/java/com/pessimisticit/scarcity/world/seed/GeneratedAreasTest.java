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
import com.pessimisticit.scarcity.world.model.Item;
import com.pessimisticit.scarcity.world.model.Material;
import com.pessimisticit.scarcity.world.model.Materials;
import com.pessimisticit.scarcity.world.model.Position;
import com.pessimisticit.scarcity.world.model.Prototypes;
import com.pessimisticit.scarcity.world.model.Scenery;
import com.pessimisticit.scarcity.world.model.Stairs;
import com.pessimisticit.scarcity.world.model.Stash;
import com.pessimisticit.scarcity.world.model.character.Characters;
import com.pessimisticit.scarcity.world.model.item.Armour;
import com.pessimisticit.scarcity.world.model.item.Equippable;
import com.pessimisticit.scarcity.world.model.item.Shield;
import com.pessimisticit.scarcity.world.model.item.Weapon;
import com.pessimisticit.scarcity.world.model.rules.Dungeon;
import com.pessimisticit.scarcity.world.model.rules.DungeonBranch;
import com.pessimisticit.scarcity.world.model.rules.SpawnTable;
import com.pessimisticit.scarcity.world.seed.GeneratedAreas.GeneratedArea;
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
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import org.assertj.core.api.InstanceOfAssertFactories;
import org.junit.jupiter.api.Test;

/** Generated areas (#311): what world-gen lays out, with the stairs, the mobs and the finds placed in it. */
class GeneratedAreasTest {

    /**
     * Areas about a fifth of the full ranges' mean size, for tests of placement, the log or the
     * draws rather than of size (#441, #442): an area's cost grows faster than its size, and the
     * stairs and spawns are most crowded here.
     */
    private static final AreaShape.Ranges SMALL = new AreaShape.Ranges(20.0, 30.0, 15.0, 22.0, 1.0, 1.3);

    @Test
    void nothingStartsInsideOrTouchingAWall() {
        // Small areas (#442): placing the stairs and the mobs doesn't depend on an area's size,
        // and full-size areas made this the slowest test in the module.
        Characters characters = Characters.standard();
        for (int seed = 0; seed < 200; seed++) {
            GeneratedArea generated = new GeneratedAreas(SMALL, SpawnTable.of(SpawnTable.DUNGEON))
                    .make(seed % 16, new SplittableRandom(seed));
            assertClear(generated, generated.up(), GeneratedAreas.PASSER_RADIUS,
                    "who arrives on the stairs up, seed " + seed);
            assertClear(generated, generated.stairsDown().getFirst().position(), 0.0, "the stairs down, seed " + seed);
            List<Entity> bodies = new ArrayList<>(List.of(characters
                    .make(characters.defaultChoice(), "alice", new SplittableRandom(seed)).player()
                    .withPosition(generated.up())));
            for (Inhabitant mob : generated.mobs()) {
                Entity body = mob.creature();
                assertClear(generated, body.position(), body.radius(), "the " + body.name() + ", seed " + seed);
                assertThat(bodies).as("the " + body.name() + " clear of the others, seed " + seed).allSatisfy(other ->
                        assertThat(body.position().distanceTo(other.position()))
                                .isGreaterThan(body.radius() + other.radius()));
                bodies.add(body);
            }
            assertThat(generated.walls()).allSatisfy(wall -> assertThat(wall.prototype()).isEqualTo("wall"));
        }
    }

    @Test
    void aDrunkardsWalkAreaHoldsItsMobsAndStairsWhereItsBiggestCreatureCanGo() {
        int made = 0;
        for (int seed = 0; made < 40; seed++) {
            String way = GeneratedAreas.STRATEGIES.get(
                    new Draws(new SplittableRandom(seed)).categorical(GeneratedAreas.STRATEGY_WEIGHTS).value());
            if (!way.equals("voronoi-drunkards-walk")) {
                continue;
            }
            GeneratedArea generated = new GeneratedAreas(made % 4 == 0 ? AreaShape.Ranges.FULL : SMALL,
                    SpawnTable.of(SpawnTable.DUNGEON)).make(made % 16, new SplittableRandom(seed));
            Set<Cell> reached = reached(generated, generated.passage());
            assertThat(reached).as("the stairs down, seed " + seed)
                    .contains(cellAt(generated, generated.stairsDown().getFirst().position()));
            assertThat(generated.mobs()).as("mobs, seed " + seed).isNotEmpty().allSatisfy(mob ->
                    assertThat(reached).contains(cellAt(generated, mob.creature().position())));
            made++;
        }
    }

    /**
     * The cells a creature of {@code radius} can go to from the stairs up, by the rule controllers plan with
     * (docs/areas.md, "Cells").
     */
    private static Set<Cell> reached(GeneratedArea generated, double radius) {
        return reached(generated, radius, Set.of());
    }

    /** Those of {@link #reached(GeneratedArea, double)} it can go to without entering one of {@code shut}. */
    private static Set<Cell> reached(GeneratedArea generated, double radius, Set<Cell> shut) {
        Map<String, Cell> cells = new HashMap<>();
        generated.cells().forEach(cell -> cells.put(cell.id(), cell));
        Cell up = cellAt(generated, generated.up());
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
    private static Cell cellAt(GeneratedArea generated, Position position) {
        return OpenFloor.at(generated.cells().stream().filter(cell -> cell.kind().open()).toList(), position);
    }

    @Test
    void everyStrategysFindsLieWhereACharacterCanGoClearOfStairsWallsAndEachOther() {
        Map<String, Integer> made = new HashMap<>();
        for (int seed = 0; made.size() < GeneratedAreas.STRATEGIES.size() || Collections.min(made.values()) < 10;
                seed++) {
            String way = GeneratedAreas.STRATEGIES.get(
                    new Draws(new SplittableRandom(seed)).categorical(GeneratedAreas.STRATEGY_WEIGHTS).value());
            if (made.merge(way, 1, Integer::sum) > 10) {
                continue;
            }
            GeneratedArea generated = new GeneratedAreas(SMALL, SpawnTable.of(SpawnTable.DUNGEON))
                    .make(seed % 16, new SplittableRandom(seed));
            String which = way + ", seed " + seed;
            Set<Cell> reached = reached(generated, GeneratedAreas.PASSER_RADIUS);
            assertThat(generated.finds()).as(which).isNotEmpty();
            List<Entity> others = new ArrayList<>(List.of(generated.stairsUp().getFirst(),
                    generated.stairsDown().getFirst()));
            for (FilledStash find : generated.finds()) {
                Entity stash = find.stash();
                assertThat(reached).as(which).contains(cellAt(generated, stash.position()));
                assertClear(generated, stash.position(), stash.radius(), "a find, " + which);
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
            GeneratedArea generated = new GeneratedAreas(SMALL, SpawnTable.of(SpawnTable.DUNGEON))
                    .make(seed % 17, new SplittableRandom(seed));
            String which = "seed " + seed;
            Set<Cell> reached = reached(generated, GeneratedAreas.PASSER_RADIUS);
            Set<Cell> shut = new HashSet<>();
            for (Entity piece : generated.scenery()) {
                made.merge(piece.prototype(), 1, Integer::sum);
                double radius = ((Scenery) piece).mounted() ? 0.0 : piece.radius();
                assertClear(generated, piece.position(), radius * 0.999, piece.prototype() + ", " + which);
                if (!piece.overlap()) {
                    generated.cells().stream().filter(cell -> cell.kind().open()
                            && cell.distanceTo(piece.position())
                            <= piece.radius() + GeneratedAreas.PASSER_RADIUS + 0.05)
                            .forEach(shut::add);
                }
            }
            Set<Cell> left = reached(generated, GeneratedAreas.PASSER_RADIUS, shut);
            reached.removeAll(shut);
            assertThat(left).as(which).containsAll(reached);
            Stream.of(generated.stairsUp(), generated.stairsDown()).flatMap(List::stream)
                    .forEach(stairs -> assertThat(shut).as(which).doesNotContain(cellAt(generated, stairs.position())));
            generated.finds().forEach(find ->
                    assertThat(left).as(which).contains(cellAt(generated, find.stash().position())));
        }
        DungeonBranch branch = SpawnTable.of(SpawnTable.DUNGEON).dungeonBranch();
        // What only an altar has is AltarTest's.
        made.remove(Scenery.ALTAR);
        branch.altarFixtures().values().forEach(made.keySet()::removeAll);
        // What only a fortress has is FortressFloorTest's.
        Set<String> usual = Stream.of(branch.scenery(), branch.marks()).map(Map::values).flatMap(Collection::stream)
                .flatMap(List::stream).collect(Collectors.toSet());
        branch.fortressFittings().values().forEach(pieces -> pieces.values()
                .forEach(fittings -> fittings.stream().filter(name -> !usual.contains(name)).forEach(made::remove)));
        assertThat(made).containsOnlyKeys(Stream.of(branch.scenery(), branch.marks()).map(Map::values)
                .flatMap(Collection::stream).flatMap(List::stream)
                .filter(name -> branch.altarFixtures().values().stream().noneMatch(fixtures -> fixtures.contains(name)))
                .toArray(String[]::new));
    }

    @Test
    void nothingShowsTheTilingByLyingOnTheMiddlesOfItsCells() {
        int all = 0;
        int centred = 0;
        for (int seed = 0; seed < 20; seed++) {
            GeneratedArea generated = new GeneratedAreas(SMALL, SpawnTable.of(SpawnTable.DUNGEON))
                    .make(seed % 16, new SplittableRandom(seed));
            List<Entity> lying = Stream.of(generated.stairsUp(), generated.stairsDown(), generated.scenery(),
                    generated.finds().stream().map(FilledStash::stash).toList()).<Entity>flatMap(List::stream).toList();
            all += lying.size();
            centred += (int) lying.stream().filter(entity -> cellAt(generated, entity.position()).position()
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
            GeneratedArea generated = new GeneratedAreas(SMALL, SpawnTable.of(SpawnTable.DUNGEON))
                    .make(seed % 16, new SplittableRandom(seed));
            rough += generated.material().name().startsWith("rough-") ? 1 : 0;
            dark += Set.of(Floor.ROCK, Floor.SOIL).contains(generated.floor()) ? 1 : 0;
        }
        assertThat(rough).isBetween(70, 95);
        assertThat(dark).isBetween(55, 85);
    }

    @Test
    void theBottomHasThePrizeInReachInsteadOfStairsDown() {
        DungeonBranch branch = SpawnTable.of(SpawnTable.DUNGEON).dungeonBranch();
        for (int seed = 0; seed < 20; seed++) {
            GeneratedArea generated = new GeneratedAreas(SMALL, SpawnTable.of(SpawnTable.DUNGEON))
                    .make(16, 2, List.of(), List.of(), new SplittableRandom(seed));
            String which = "seed " + seed;
            assertThat(generated.stairsDown()).as(which).isEmpty();
            assertThat(generated.stairsUp()).as(which).hasSize(2);
            List<FilledStash> prizes = generated.finds().stream()
                    .filter(find -> ((Stash) find.stash()).prize() != null).toList();
            assertThat(prizes).as(which).singleElement().satisfies(find -> {
                assertThat(find.items()).extracting(Item::prototype).containsExactly(branch.prize());
                assertThat(((Stash) find.stash()).prize()).isEqualTo(find.items().getFirst().id());
                assertThat(reached(generated, GeneratedAreas.PASSER_RADIUS))
                        .contains(cellAt(generated, find.stash().position()));
            });
        }
    }

    @Test
    void anAreaHasFindsByItsSize() {
        AreaShape.Ranges large = new AreaShape.Ranges(40.0, 42.0, 30.0, 32.0, 1.0, 1.3);
        AreaShape.Ranges small = new AreaShape.Ranges(20.0, 21.0, 15.0, 16.0, 1.0, 1.3);
        double perFind = SpawnTable.of(SpawnTable.DUNGEON).dungeonBranch().squareMetresPerFind();
        assertThat(meanFinds(large)).isCloseTo(41.0 * 31.0 / perFind, within(0.5));
        assertThat(meanFinds(small)).as("at least one").isCloseTo(1.0, within(0.5));
    }

    /** The finds of an area of {@code ranges}, on average over 40. */
    private static double meanFinds(AreaShape.Ranges ranges) {
        return IntStream.range(0, 40).map(seed -> new GeneratedAreas(ranges, SpawnTable.of(SpawnTable.DUNGEON))
                .make(0, new SplittableRandom(seed)).finds().size()).average().orElseThrow();
    }

    @Test
    void aMainDungeonAreaHasAtLeastItsBranchsFloorAndATooSmallRangeStillMakesOne() {
        double least = SpawnTable.of(SpawnTable.DUNGEON).dungeonBranch().minFloorArea();
        for (int seed = 0; seed < 60; seed++) {
            GeneratedArea generated = GeneratedAreas.mainDungeon().make(seed % 5, new SplittableRandom(seed));
            assertThat(Ground.floorArea(generated.cells())).as("floor, seed " + seed)
                    .isGreaterThanOrEqualTo(least);
        }
        AreaShape.Ranges tiny = new AreaShape.Ranges(10.0, 11.0, 10.0, 11.0, 1.0, 1.1);
        GeneratedArea generated = new GeneratedAreas(tiny, SpawnTable.of(SpawnTable.DUNGEON))
                .make(0, new SplittableRandom(1));
        assertThat(Ground.floorArea(generated.cells())).isPositive().isLessThan(least);
    }

    @Test
    void aMainDungeonAreaHasAStairsUpForEachThatLeadsToItAndTwoToFiveDownAllApartAndInReach() {
        Set<Integer> downs = new HashSet<>();
        for (int seed = 0; seed < 80; seed++) {
            int ups = 1 + seed % 5;
            GeneratedArea generated = GeneratedAreas.mainDungeon().make(1 + seed % 15, ups, List.of(), List.of(),
                    new SplittableRandom(seed));
            String which = "seed " + seed;
            assertThat(generated.stairsUp()).as(which).hasSize(ups);
            assertThat(generated.stairsDown().size()).as(which).isBetween(2, 5);
            downs.add(generated.stairsDown().size());
            Set<Cell> reached = reached(generated, generated.passage());
            List<Stairs> all = Stream.concat(generated.stairsUp().stream(), generated.stairsDown().stream()).toList();
            for (Stairs stairs : all) {
                assertThat(reached).as(which).contains(cellAt(generated, stairs.position()));
                assertThat(all).as(which).filteredOn(other -> other != stairs).allSatisfy(other ->
                        assertThat(other.position().distanceTo(stairs.position())).isGreaterThan(1.0));
            }
            assertThat(generated.stairsDown()).as(which)
                    .allMatch(stairs -> stairs.leadsTo().equals("Dungeon " + (generated.depth() + 1)));
            assertThat(generated.area().name()).isEqualTo("Dungeon " + generated.depth());
        }
        assertThat(downs).containsExactlyInAnyOrder(2, 3, 4, 5);
    }

    @Test
    void aFloorWithEntrancesHasOneToEachWingBesideItsStairsFurtherDown() {
        List<DungeonBranch> wings = List.of(branch("graveyard"), branch("orc barracks"));
        for (int seed = 0; seed < 20; seed++) {
            GeneratedArea generated = GeneratedAreas.mainDungeon().make(4, 3, wings, List.of(),
                    new SplittableRandom(seed));
            assertThat(generated.stairsDown()).as("seed " + seed).filteredOn(stairs -> stairs.branch() != null)
                    .extracting(Stairs::branch, Stairs::leadsTo).containsExactly(
                            tuple("graveyard", "Graveyard"), tuple("orc barracks", "Orc barracks"));
            assertThat(generated.stairsDown()).as("seed " + seed).filteredOn(stairs -> stairs.branch() == null)
                    .isNotEmpty().allMatch(stairs -> stairs.leadsTo().equals("Dungeon 5"));
        }
    }

    private static DungeonBranch branch(String name) {
        return SpawnTable.of(name).dungeonBranch();
    }

    @Test
    void whatAFloorIsPromisedLiesThere() {
        for (int seed = 0; seed < 20; seed++) {
            GeneratedArea generated = new GeneratedAreas(SMALL, SpawnTable.of(SpawnTable.DUNGEON)).make(1, 1, List.of(),
                    SpawnTable.of(SpawnTable.DUNGEON).dungeonBranch().promises(), new SplittableRandom(seed));
            assertThat(generated.finds()).flatExtracting(FilledStash::items).as("seed " + seed)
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
                GeneratedArea generated = new GeneratedAreas(SMALL, wing).make(12, 1, List.of(), List.of(),
                        new SplittableRandom(seed));
                String which = theme.name() + ", seed " + seed;
                assertThat(theme.walls()).as(which).contains(generated.material().name());
                assertThat(theme.floors()).as(which).contains(generated.floor());
                assertThat(generated.area().branch()).as(which).isEqualTo(theme.name());
                assertThat(generated.stairsDown()).as(which).isEmpty();
                assertThat(generated.finds()).as(which).filteredOn(find -> find.items().size() == theme.hoard())
                        .singleElement().satisfies(hoard -> assertThat(reached(generated, GeneratedAreas.PASSER_RADIUS))
                                .contains(cellAt(generated, hoard.stash().position())));
            }
        }
    }

    @Test
    void mobsStartAwayFromEveryStairsUp() {
        long near = 0;
        int all = 0;
        for (int seed = 0; seed < 100; seed++) {
            GeneratedArea generated = GeneratedAreas.mainDungeon().make(3, 4, List.of(), List.of(),
                    new SplittableRandom(seed));
            near += generated.mobs().stream().filter(mob -> generated.stairsUp().stream().anyMatch(stairs ->
                    stairs.position().distanceTo(mob.creature().position()) < Population.ARRIVAL_CLEAR)).count();
            all += generated.mobs().size();
        }
        assertThat((double) near / all).as("only where a small area has no other room").isLessThan(0.1);
    }

    @Test
    void theFirstFloorIsExtraLargeWithTheMobsOfAnOrdinaryOne() {
        List<GeneratedArea> first = fortyAt(0);
        List<GeneratedArea> ordinary = fortyAt(3);
        ToDoubleFunction<GeneratedArea> box = generated -> generated.width() * generated.height();
        assertThat(mean(first, box)).isGreaterThan(1.3 * mean(ordinary, box));
        double mobs = mean(ordinary, generated -> generated.mobs().size());
        assertThat(mean(first, generated -> generated.mobs().size())).isCloseTo(mobs, within(0.2 * mobs));
    }

    private static List<GeneratedArea> fortyAt(int depth) {
        return IntStream.range(0, 40)
                .mapToObj(seed -> GeneratedAreas.mainDungeon().make(depth, new SplittableRandom(seed))).toList();
    }

    private static double mean(List<GeneratedArea> areas, ToDoubleFunction<GeneratedArea> value) {
        return areas.stream().mapToDouble(value).average().orElseThrow();
    }

    @Test
    void anAreaIsAFunctionOfItsDraws() {
        GeneratedArea first = GeneratedAreas.mainDungeon().make(3, new SplittableRandom(7));
        GeneratedArea second = GeneratedAreas.mainDungeon().make(3, new SplittableRandom(7));

        assertThat(first.walls()).usingRecursiveFieldByFieldElementComparator().isEqualTo(second.walls());
        assertThat(first.up()).isEqualTo(second.up());
        assertThat(first.mobs()).usingRecursiveComparison().isEqualTo(second.mobs());
        assertThat(first.material()).isEqualTo(second.material());
        assertThat(first.finds()).usingRecursiveComparison().isEqualTo(second.finds());
    }

    @Test
    void theStrategyIsDrawnAndTheLogNamesTheTessellationAndGeneratorWithTheirParameters() {
        Set<Object> seen = new HashSet<>();
        for (int seed = 0; seed < 100; seed++) {
            GeneratedArea generated = new GeneratedAreas(SMALL, Mice.TABLE).make(0, new SplittableRandom(seed));
            String way = Mice.STRATEGIES.get(new Draws(new SplittableRandom(seed)).categorical(Mice.WEIGHTS).value());
            seen.add(way);
            assertThat(generated.tessellation().get("type"))
                    .isEqualTo(way.replace("-maze", "").replace("-drunkards-walk", ""));
            String generatorType = generatorType(way);
            assertThat(generated.generator().get("type"))
                    .isEqualTo(generatorType);
            assertThat(generated.tessellation().get("params")).asInstanceOf(InstanceOfAssertFactories.MAP).isNotEmpty();
            assertThat(generated.generator().get("params")).asInstanceOf(InstanceOfAssertFactories.MAP).isNotEmpty();
        }
        assertThat(seen).containsExactlyInAnyOrder("squares", "voronoi", "penrose", "hexagons", "rhombille",
                "rhombitrihexagonal", "squares-maze", "rhombille-maze", "voronoi-drunkards-walk");
    }

    @Test
    void aVoronoiAreaDrawsItsRelaxationRoundsAndTheLogShowsThem() {
        Set<Object> rounds = new HashSet<>();
        for (int seed = 0; seed < 60; seed++) {
            GeneratedArea generated = new GeneratedAreas(SMALL, Mice.TABLE).make(0, new SplittableRandom(seed));
            Map<?, ?> params = (Map<?, ?>) generated.tessellation().get("params");
            if (!"voronoi".equals(generated.tessellation().get("type"))) {
                assertThat(params.containsKey("relaxations")).isFalse();
                continue;
            }
            assertThat((int) params.get("relaxations")).isBetween(0, GeneratedAreas.RELAXATION_WEIGHTS.size() - 1);
            rounds.add(params.get("relaxations"));
        }
        assertThat(rounds).as("rounds seen over 60 seeds").hasSizeGreaterThan(2);
    }

    @Test
    void theMouseIsVariedAroundItsPrototype() {
        Entity prototype = Prototypes.standard().get("mouse");
        for (int seed = 0; seed < 50; seed++) {
            Entity mouse = new GeneratedAreas(SMALL, Mice.TABLE).make(0, new SplittableRandom(seed)).mobs().getFirst()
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
            GeneratedArea generated = new GeneratedAreas(SMALL, Mice.TABLE).make(0, new SplittableRandom(seed));
            SplittableRandom rng = new SplittableRandom(seed);
            new Draws(rng).categorical(Mice.WEIGHTS);
            Material material = new Chance(rng).wallMaterial(List.of());
            assertThat(generated.material()).isEqualTo(material);
            seen.add(material.name());
            WallOutlines wallOutlines = new WallOutlines(generated);
            for (Entity wall : generated.walls()) {
                // The walls on the area's edge are bedrock (#387): AreaOutlineTest.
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
            GeneratedArea generated = new GeneratedAreas(SMALL, Mice.TABLE).make(1, new SplittableRandom(seed));
            assertVaried(generated.stairsUp().getFirst().mass(), Prototypes.standard().get("stairs-up").mass());
            assertVaried(generated.stairsDown().getFirst().mass(), Prototypes.standard().get("stairs-down").mass());
            assertThat(generated.stairsUp().getFirst().position()).isEqualTo(generated.up());
        }
    }

    @Test
    void everyAreaHasStairsUpStairsDownAndMobs() {
        for (int depth : List.of(1, 2, 7)) {
            GeneratedArea generated = GeneratedAreas.mainDungeon().make(depth, new SplittableRandom(depth));
            assertThat(generated.area().depth()).isEqualTo(depth);
            Stairs down = (Stairs) generated.stairsDown().getFirst();
            assertThat(down.to()).isNull();
            assertThat(down.leadsDown()).isTrue();
            assertThat(((Stairs) generated.stairsUp().getFirst()).leadsDown()).isFalse();
            assertThat(down.position()).isNotEqualTo(generated.stairsUp().getFirst().position());
            assertThat(generated.mobs()).isNotEmpty();
        }
    }

    private static void assertClear(GeneratedArea generated, Position position, double radius, String what) {
        WallOutlines wallOutlines = new WallOutlines(generated);
        for (Entity wall : generated.walls()) {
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
