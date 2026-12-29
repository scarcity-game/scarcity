package com.pessimisticit.scarcity.world.model.rules;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import com.pessimisticit.scarcity.world.model.Content;
import com.pessimisticit.scarcity.world.model.Enchantment;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.GameSeed;
import com.pessimisticit.scarcity.world.model.Item;
import com.pessimisticit.scarcity.world.model.ItemPrototypes;
import com.pessimisticit.scarcity.world.model.Quality;
import com.pessimisticit.scarcity.world.model.item.Armour;
import com.pessimisticit.scarcity.world.model.item.Equippable;
import com.pessimisticit.scarcity.world.model.item.Jewellery;
import com.pessimisticit.scarcity.world.model.item.Potion;
import com.pessimisticit.scarcity.world.model.item.Shield;
import com.pessimisticit.scarcity.world.model.item.Weapon;
import com.pessimisticit.scarcity.world.model.mob.Mobs;
import com.pessimisticit.scarcity.world.model.mob.Variant;
import com.pessimisticit.scarcity.world.model.rules.EnchantmentKind;
import com.pessimisticit.scarcity.world.model.rules.Promise;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.SplittableRandom;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/** The game's wings (#1642): which a game has, and what lives and lies in them. */
class DungeonTest {

    private static final Dungeon DUNGEON = Dungeon.standard();

    /** The depths of the areas of a wing, by the depth it is entered from. */
    private static final Map<Integer, List<Integer>> DEPTHS = Map.of(4, List.of(5), 8, List.of(9, 10, 11, 12),
            12, List.of(13, 14, 15, 16, 17, 18, 19, 20));

    /** How many wings are entered from each floor. */
    private static final Map<Integer, Integer> ENTRANCES = Map.of(4, 2, 8, 2, 12, 4);

    private static GameSeed seed(int value) {
        return new GameSeed(value, "abc123");
    }

    @Test
    void everyGameHasItsWingsOnFloorsFourEightAndTwelveNoneTwiceAndAlwaysTheSame() {
        Set<List<DungeonBranch>> plans = new HashSet<>();
        for (int value = 0; value < 200; value++) {
            List<DungeonBranch> all = new ArrayList<>();
            for (int depth = 0; depth <= 16; depth++) {
                List<DungeonBranch> wings = DUNGEON.wingsFrom(depth, seed(value));
                int entrance = depth;
                assertThat(wings).as("floor " + depth).hasSize(ENTRANCES.getOrDefault(depth, 0))
                        .isEqualTo(DUNGEON.wingsFrom(depth, seed(value)))
                        .allMatch(wing -> wing.enteredFrom(entrance));
                all.addAll(wings);
            }
            assertThat(all).doesNotHaveDuplicates();
            plans.add(all);
        }
        assertThat(plans).as("different games, different wings").hasSizeGreaterThan(20);
        assertThat(DUNGEON.wingsFrom(4, null)).as("a game without a seed").isEmpty();
    }

    @Test
    void aWingIsAsDeepAsItsEntranceSaysAndNamesItsAreas() {
        DungeonBranch graveyard = DUNGEON.branch("graveyard").dungeonBranch();
        assertThat(graveyard.areaName(5)).isEqualTo("Graveyard");
        assertThat(graveyard.areaName(9)).isEqualTo("Graveyard 1");
        assertThat(graveyard.areaName(20)).isEqualTo("Graveyard 8");
        assertThat(DEPTHS.values()).allSatisfy(depths -> assertThat(depths).filteredOn(graveyard::isBottom)
                .containsExactly(depths.getLast()));
    }

    @Test
    void mostOfWhatLivesInAWingBelongsThereWhereverItIsEnteredFrom() {
        for (SpawnTable wing : DUNGEON.wings()) {
            Map<Rarity, List<String>> mobs = wing.dungeonBranch().mobs();
            assertThat(wing.chances(9)).as("any species may turn up").containsOnlyKeys(Mobs.standard().all().keySet());
            DEPTHS.forEach((entrance, depths) -> {
                if (wing.dungeonBranch().enteredFrom(entrance)) {
                    depths.forEach(depth -> assertThat(stray(mobs, wing.chances(depth)))
                            .as(wing.dungeonBranch().name() + " at " + depth).isBetween(0.005, 0.25));
                }
            });
        }
    }

    @Test
    void everyGameHasTheUndeadsAndTheDemonsTwelveAreasBehindFloorTwelve() {
        assertThat(DUNGEON.everyGames()).extracting(wing -> wing.dungeonBranch().areaName(24))
                .containsExactly("Place of restlessness 12", "Place of torment 12");
        for (int value = 0; value < 20; value++) {
            assertThat(DUNGEON.wingsFrom(12, seed(value))).as("game " + value)
                    .containsAll(DUNGEON.everyGames().stream().map(SpawnTable::dungeonBranch).toList());
        }
        List<Integer> depths = IntStream.rangeClosed(13, 24).boxed().toList();
        assertThat(DUNGEON.everyGames()).allSatisfy(wing -> {
            DungeonBranch branch = wing.dungeonBranch();
            assertThat(depths).filteredOn(branch::isBottom).containsExactly(24);
            assertThat(branch.mobLevel(13)).isEqualTo(36.0);
            assertThat(branch.mobLevel(24)).isEqualTo(64.0);
            assertThat(depths).allSatisfy(depth -> assertThat(stray(branch.mobs(), wing.chances(depth)))
                    .as(branch.name() + " at " + depth).isBetween(0.005, 0.25));
            assertThat(wing.hoard(new SplittableRandom(1), 24)).hasSize(8);
        });
    }

    private static double stray(Map<Rarity, List<String>> mobs, Map<String, Double> chances) {
        return mobs.get(Rarity.STRAY).stream().mapToDouble(chances::get).sum();
    }

    @Test
    void everyGameIsPromisedGearAndPotionsOnFloorsOneToThree() {
        List<Promise> gear = DUNGEON.main().dungeonBranch().promises().stream().filter(Promise::enchanted).toList();
        assertThat(gear).hasSize(2);
        Set<List<Integer>> places = new HashSet<>();
        for (int value = 0; value < 200; value++) {
            GameSeed seed = seed(value);
            List<Integer> found = gear.stream().flatMap(promise -> IntStream.rangeClosed(0, 16).filter(depth ->
                    DUNGEON.promises(depth, seed).contains(promise)).boxed()).toList();
            assertThat(found).as("game " + value).hasSize(2).allMatch(depth -> depth >= 1 && depth <= 3);
            assertThat(IntStream.rangeClosed(1, 3).mapToObj(depth -> DUNGEON.promises(depth, seed))
                    .flatMap(List::stream).filter(promise -> !promise.enchanted())).as("potions, game " + value)
                    .hasSize(2);
            places.add(found);
        }
        assertThat(places).as("anywhere").hasSize(9);
        assertThat(DUNGEON.promises(1, null)).as("a game without a seed").isEmpty();
    }

    @Test
    void theFirstFloorHasDartsAndRocksToThrowAndAPotionInEveryGame() {
        List<Item> found = DUNGEON.promises(0, null).stream()
                .map(promise -> DUNGEON.main().promised(new SplittableRandom(1), 0, promise)).toList();
        assertThat(found).filteredOn(Potion.class::isInstance).hasSize(1);
        assertThat(found).filteredOn(Item::throwable).extracting(Item::prototype, Item::count)
                .containsExactlyInAnyOrder(tuple("dart", 8.0), tuple("dart", 8.0), tuple("dart", 8.0),
                        tuple("rock", 5.0), tuple("rock", 5.0));
        assertThat(DUNGEON.promises(0, seed(3))).isEqualTo(DUNGEON.promises(0, null));
    }

    @Test
    void enchantedFindsGetCommonerAndStrongerFurtherDownAndJewelleryAlwaysIs() {
        double before = 0.0;
        double level = 0.0;
        for (int depth : List.of(0, 5, 15)) {
            SplittableRandom rng = new SplittableRandom(depth);
            List<Equippable> gear = Stream.generate(() -> DUNGEON.main().find(rng, depth)).limit(5000)
                    .filter(Equippable.class::isInstance).map(Equippable.class::cast).toList();
            assertThat(gear).filteredOn(Jewellery.class::isInstance).isNotEmpty()
                    .allMatch(item -> item.enchantment() != null);
            List<Enchantment> enchantments = gear.stream().filter(Equippable::takesQuality)
                    .map(Equippable::enchantment).filter(Objects::nonNull).toList();
            double share = enchantments.size() / (double) gear.size();
            double mean = enchantments.stream().mapToInt(Enchantment::level).average().orElseThrow();
            assertThat(share).as("floor " + depth).isGreaterThan(before + 0.02);
            assertThat(mean).as("floor " + depth).isGreaterThan(level);
            before = share;
            level = mean;
        }
    }

    @Test
    void everyKindFitsSomethingToFindAndEveryLevelOfItCanBeMade() {
        List<Equippable> gear = DUNGEON.main().dungeonBranch().finds().values().stream().flatMap(List::stream)
                .map(find -> ItemPrototypes.standard().get(find.prototype())).filter(Equippable.class::isInstance)
                .map(Equippable.class::cast).toList();
        List<EnchantmentKind> kinds = Content.get().enchantments();
        assertThat(kinds).allSatisfy(kind -> {
            assertThat(gear).anyMatch(kind::fits);
            for (int level = 1; level <= kind.levels(); level++) {
                assertThat(kind.enchantmentOf().at(level).level()).isEqualTo(level);
            }
        });
        assertThat(gear).as("everything can be enchanted").allMatch(item -> kinds.stream().anyMatch(kind ->
                kind.fits(item)));
    }

    @Test
    void aHoardIsOfDifferentGoodThingsNoneOfThemCommonThere() {
        for (SpawnTable wing : DUNGEON.wings()) {
            Set<String> common = wing.dungeonBranch().finds().get(Rarity.COMMON).stream().map(Find::prototype)
                    .collect(Collectors.toSet());
            for (int seed = 0; seed < 20; seed++) {
                List<Item> hoard = wing.hoard(new SplittableRandom(seed), 12);
                assertThat(hoard).hasSize(4).extracting(Item::prototype).doesNotHaveDuplicates()
                        .noneMatch(common::contains);
                assertThat(hoard).filteredOn(item -> item instanceof Equippable gear && gear.takesQuality())
                        .allMatch(item -> Set.of(Quality.FINE, Quality.MASTERWORK).contains(item.quality()));
            }
        }
    }

    @Test
    void everyGameHasEachCraftedFloorOnceFromOneOfFloorsFourToSeven() {
        Set<List<Integer>> places = new HashSet<>();
        for (int value = 0; value < 200; value++) {
            GameSeed seed = seed(value);
            List<Integer> found = new ArrayList<>();
            for (SpawnTable crafted : DUNGEON.crafted()) {
                List<Integer> depths = IntStream.rangeClosed(0, 16).filter(depth ->
                        DUNGEON.craftedFrom(depth, seed).contains(crafted.dungeonBranch())).boxed().toList();
                assertThat(depths).as(crafted.dungeonBranch().name()).hasSize(1).allMatch(depth -> depth >= 4
                        && depth <= 7);
                found.addAll(depths);
            }
            assertThat(found).as("no two from one floor").doesNotHaveDuplicates();
            places.add(found);
        }
        assertThat(places).as("anywhere").hasSize(12);
        assertThat(DUNGEON.craftedFrom(4, null)).as("a game without a seed").isEmpty();
        assertThat(DUNGEON.wings()).as("no wing").noneMatch(wing -> wing.dungeonBranch().crafted());
    }

    @Test
    void theGladiatorsTombHoldsAFineWeaponOfEveryOneHandedSkillATowerShieldAndAFightersRing() {
        Set<String> skills = ItemPrototypes.standard().all().values().stream()
                .filter(item -> item instanceof Weapon weapon && weapon.slots().size() == 1)
                .map(item -> ((Weapon) item).weapon().skill()).collect(Collectors.toSet());
        for (int seed = 0; seed < 30; seed++) {
            List<Item> hoard = lying("gladiator's tomb", seed);
            assertThat(hoard).filteredOn(Weapon.class::isInstance)
                    .extracting(item -> ((Weapon) item).weapon().skill()).containsExactlyInAnyOrderElementsOf(skills);
            assertThat(hoard).filteredOn(item -> ((Equippable) item).takesQuality())
                    .allMatch(item -> item.quality() == Quality.FINE);
            assertThat(hoard).filteredOn(Shield.class::isInstance).extracting(Item::prototype)
                    .containsExactly("tower-shield");
            assertThat(hoard).filteredOn(Jewellery.class::isInstance).singleElement().satisfies(ring ->
                    assertThat(((Jewellery) ring).enchantment().name()).isNotEqualTo("intelligence"));
        }
    }

    /** What lies on the plan of the crafted floor {@code name}, made. */
    private static List<Item> lying(String name, int seed) {
        SpawnTable table = DUNGEON.branch(name);
        SplittableRandom rng = new SplittableRandom(seed);
        return table.dungeonBranch().plan().all(FloorPlan.Lying.class).stream()
                .map(lying -> table.treasure(rng, 6, lying.treasure())).toList();
    }

    @Test
    void theTrashPitHoldsFiveEnchantedPiecesAndOneBeastWithThreeTimesTheHp() {
        List<FloorPlan.Mob> mobs = DUNGEON.branch("trash pit").dungeonBranch().plan().all(FloorPlan.Mob.class);
        assertThat(mobs).hasSize(1);
        Variant beast = mobs.getFirst().variant();
        for (int seed = 0; seed < 30; seed++) {
            assertThat(lying("trash pit", seed)).hasSize(5)
                    .allMatch(item -> item instanceof Weapon || item instanceof Armour || item instanceof Shield)
                    .allMatch(item -> ((Equippable) item).enchantment() != null);
            Entity made = new Spawned(new SplittableRandom(seed)).varied(beast.entity());
            Entity usual = new Spawned(new SplittableRandom(seed)).varied(
                    new Variant(beast.species(), beast.level(), beast.build(), null).entity());
            assertThat(made.maxHp() / usual.maxHp()).as(made.name()).isBetween(2.9, 3.1);
            assertThat(made.hp()).as("whole").isEqualTo(made.maxHp());
        }
    }
}
