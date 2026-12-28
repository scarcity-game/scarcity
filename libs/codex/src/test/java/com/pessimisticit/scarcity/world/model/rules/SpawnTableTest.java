package com.pessimisticit.scarcity.world.model.rules;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;

import com.pessimisticit.scarcity.world.model.Item;
import com.pessimisticit.scarcity.world.model.ItemPrototypes;
import com.pessimisticit.scarcity.world.model.Prototypes;
import com.pessimisticit.scarcity.world.model.Quality;
import com.pessimisticit.scarcity.world.model.item.Equippable;
import com.pessimisticit.scarcity.world.model.item.Potion;
import com.pessimisticit.scarcity.world.model.mob.Mobs;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.SplittableRandom;
import org.junit.jupiter.api.Test;

/** What lives and lies on each floor (#1507, #1627): the weights' shape, and the main dungeon as the game has it. */
class SpawnTableTest {

    private static final SpawnTable DUNGEON = SpawnTable.of(SpawnTable.DUNGEON);

    /** The main dungeon's floors, 0 to 16. */
    private static final int FLOORS = 17;

    /** A branch of {@code mobs}, each floor meant for a quarter of a level more than the one above. */
    private record Quarters(Map<Rarity, List<String>> mobs, Map<Rarity, List<Find>> finds)
            implements DungeonBranch {

        Quarters(Map<Rarity, List<String>> mobs) {
            this(mobs, Map.of());
        }

        @Override
        public String name() {
            return "quarters";
        }

        @Override
        public double squareMetresPerMob() {
            return 100.0;
        }

        @Override
        public double squareMetresPerFind() {
            return 100.0;
        }

        @Override
        public double mobLevel(int depth) {
            return (depth + 1) / 4.0;
        }
    }

    /** Bats common and jackals rare, both level 1, which floor 3 is meant for: they differ in rarity alone. */
    private static final SpawnTable ON_THREE = new SpawnTable(new Quarters(
            Map.of(Rarity.COMMON, List.of("cave-bat"), Rarity.RARE, List.of("jackal"))));

    @Test
    void onAFloorThatSuitsThemAlikeTheChanceIsTheRarity() {
        Map<String, Double> chances = ON_THREE.chances(3);
        assertThat(chances.get("cave-bat")).isCloseTo(10.0 / 10.5, within(1e-12));
        assertThat(chances.get("jackal")).isCloseTo(0.5 / 10.5, within(1e-12));
    }

    @Test
    void aSpeciesIsLikeliestAtHomeAndLingersDeeperThanItStraysUp() {
        double home = ON_THREE.weights(3, 1.0).get("cave-bat");
        double twiceAsDeep = ON_THREE.weights(7, 1.0).get("cave-bat");
        double halfAsDeep = ON_THREE.weights(1, 1.0).get("cave-bat");
        assertThat(home).isEqualTo(10.0);
        assertThat(twiceAsDeep).isLessThan(home).isGreaterThan(halfAsDeep);
        assertThat(halfAsDeep).as("rare up there, never impossible").isPositive();
    }

    @Test
    void everyFloorsMobsAreAboutTheLevelItIsMeantForAndFewAreFarAboveIt() {
        for (int depth = 0; depth < FLOORS; depth++) {
            double meant = DUNGEON.dungeonBranch().mobLevel(depth);
            double mean = 0.0;
            double farAbove = 0.0;
            for (Map.Entry<String, Double> chance : DUNGEON.chances(depth).entrySet()) {
                double level = Prototypes.standard().get(chance.getKey()).attributes().level();
                mean += chance.getValue() * level;
                farAbove += level > 2 * meant ? chance.getValue() : 0.0;
            }
            assertThat(mean).as("floor " + depth).isBetween(0.8 * meant, 1.3 * meant);
            assertThat(farAbove).as("floor " + depth).isLessThan(0.05);
        }
    }

    @Test
    void aSpeciesTooBigIsNeverDrawn() {
        double ogre = Prototypes.standard().get("ogre").radius();
        SplittableRandom rng = new SplittableRandom(1);
        for (int i = 0; i < 500; i++) {
            assertThat(Prototypes.standard().get(DUNGEON.draw(rng, 30, ogre)).radius()).isLessThanOrEqualTo(ogre);
        }
    }

    @Test
    void theDrawsFollowTheChances() {
        SplittableRandom rng = new SplittableRandom(2);
        int draws = 20_000;
        int rats = 0;
        for (int i = 0; i < draws; i++) {
            rats += DUNGEON.draw(rng, 0, 10.0).equals("giant-rat") ? 1 : 0;
        }
        assertThat((double) rats / draws).isCloseTo(DUNGEON.chances(0).get("giant-rat"), within(0.015));
    }

    @Test
    void everySpeciesLivesInTheDungeonAndEveryFloorHasAGoodSelection() {
        assertThat(DUNGEON.chances(0)).containsOnlyKeys(Mobs.standard().all().keySet());
        for (int depth = 0; depth < FLOORS; depth++) {
            assertThat(DUNGEON.chances(depth).values().stream().filter(chance -> chance >= 0.03).count())
                    .as("species seen often on floor " + depth).isGreaterThanOrEqualTo(6);
            assertThat(DUNGEON.chances(depth).values()).as("none has floor " + depth + " to itself")
                    .allMatch(chance -> chance < 0.35);
        }
    }

    @Test
    void aPieceThatNamesItsQualityKeepsItAndDeeperOnesAreFiner() {
        assertThat(finer(0)).isLessThan(finer(11)).isLessThan(finer(24));
        SplittableRandom rng = new SplittableRandom(3);
        Set<Quality> longswords = new HashSet<>();
        for (int i = 0; i < 200; i++) {
            longswords.add(DUNGEON.kit(rng, "bandit-captain", 0).getFirst().item().quality());
        }
        assertThat(longswords).as("the captain's fine longsword").containsExactly(Quality.FINE);
    }

    /** The share of an orc's plain pieces that are fine or masterwork at {@code depth}. */
    private static double finer(int depth) {
        SplittableRandom rng = new SplittableRandom(4);
        int finer = 0;
        int all = 0;
        for (int i = 0; i < 1000; i++) {
            for (Kit kit : DUNGEON.kit(rng, "orc", depth)) {
                Quality quality = kit.item().quality();
                finer += quality == Quality.FINE || quality == Quality.MASTERWORK ? 1 : 0;
                all++;
            }
        }
        return (double) finer / all;
    }

    @Test
    void aTableThatNamesASpeciesTwiceOrOneThereIsntIsRefused() {
        assertThatThrownBy(() -> listing("jackal", "jackal")).hasMessageContaining("jackal is listed twice");
        assertThatThrownBy(() -> listing("jackalope")).hasMessageContaining("there is no jackalope");
        assertThatThrownBy(SpawnTableTest::listing).hasMessageContaining("at least one");
        assertThatThrownBy(() -> SpawnTable.of("crypt")).hasMessageContaining("unknown 'crypt'");
    }

    private static SpawnTable listing(String... species) {
        return new SpawnTable(new Quarters(Map.of(Rarity.COMMON, List.of(species))));
    }

    /** The items no level is made with, on purpose: what is only ever left of something else. */
    private static final Set<String> BY_PRODUCTS = Set.of("rubble", DUNGEON.dungeonBranch().prize());

    /** The table's chance of finding {@code prototype} at {@code depth}. */
    private static double findChance(String prototype, int depth) {
        return DUNGEON.findChances(depth).entrySet().stream()
                .filter(find -> find.getKey().prototype().equals(prototype))
                .mapToDouble(Map.Entry::getValue).sum();
    }

    @Test
    void everyItemCanBeFoundButByProducts() {
        Set<String> listed = new HashSet<>(BY_PRODUCTS);
        DUNGEON.findChances(0).keySet().forEach(find -> listed.add(find.prototype()));
        assertThat(listed).as("a new item class goes in MainDungeonFinds, or here if it is a by-product or the prize")
                .isEqualTo(ItemPrototypes.standard().all().keySet());
        assertThat(DUNGEON.findChances(0).keySet()).noneMatch(find -> BY_PRODUCTS.contains(find.prototype()));
    }

    @Test
    void healingIsTheCommonestPotionOnEveryFloorAndPermanentOnesAreRare() {
        List<String> potions = ItemPrototypes.standard().all().values().stream()
                .filter(Potion.class::isInstance).map(Item::prototype).toList();
        for (int depth = 0; depth < 25; depth++) {
            double healing = findChance("potion-of-healing", depth);
            for (String potion : potions) {
                if (!"potion-of-healing".equals(potion)) {
                    assertThat(findChance(potion, depth)).as(potion + " at " + depth).isLessThan(healing);
                }
            }
            for (String lasting : List.of("potion-of-life", "potion-of-strength", "potion-of-experience")) {
                assertThat(findChance(lasting, depth)).as(lasting + " at " + depth).isLessThan(0.005);
            }
        }
    }

    @Test
    void aDeepItemIsRareOnTheFirstFloorAndAPlainOneIsFoundOnEveryFloor() {
        double deep = DUNGEON.findChances(0).entrySet().stream().filter(find -> find.getKey().homeFloor() >= 6.0)
                .mapToDouble(Map.Entry::getValue).sum();
        assertThat(deep).as("anything at home on floor 6 or below").isPositive().isLessThan(0.01);
        assertThat(findChance("chain-mail", 8)).isGreaterThan(100 * findChance("chain-mail", 0));
        assertThat(findChance("dagger", 9)).isGreaterThan(0.005).isLessThan(findChance("dagger", 0));
    }

    @Test
    void theFindsFollowTheChancesAndAreMadeLikeAnyItem() {
        SplittableRandom rng = new SplittableRandom(5);
        int draws = 5000;
        int daggers = 0;
        Set<Double> pebbles = new HashSet<>();
        for (int i = 0; i < draws; i++) {
            Item item = DUNGEON.find(rng, 0);
            daggers += item.prototype().equals("dagger") ? 1 : 0;
            if (item.prototype().equals("pebble")) {
                pebbles.add(item.count());
                assertThat(item.mass() / item.count()).as("each varied about 30 g")
                        .isBetween(20.0, 40.0).isNotEqualTo(30.0);
            }
        }
        assertThat((double) daggers / draws).isCloseTo(findChance("dagger", 0), within(0.02));
        assertThat(pebbles).as("1 to 10 of them")
                .containsExactlyInAnyOrder(1.0, 2.0, 3.0, 4.0, 5.0, 6.0, 7.0, 8.0, 9.0, 10.0);
    }

    @Test
    void deeperFindsAreFiner() {
        assertThat(finerFinds(0)).isLessThan(finerFinds(5)).isLessThan(0.1);
        assertThat(finerFinds(5)).isLessThan(finerFinds(11));
    }

    /** The share of the finds at {@code depth} that take a quality that are fine or masterwork. */
    private static double finerFinds(int depth) {
        SplittableRandom rng = new SplittableRandom(6);
        int finer = 0;
        int all = 0;
        for (int i = 0; i < 3000; i++) {
            if (DUNGEON.find(rng, depth) instanceof Equippable item && item.takesQuality()) {
                finer += item.quality() == Quality.FINE || item.quality() == Quality.MASTERWORK ? 1 : 0;
                all++;
            }
        }
        return (double) finer / all;
    }

    @Test
    void aTableThatNamesAnItemWronglyIsRefused() {
        Find dagger = new Find("dagger", 1.0);
        assertThatThrownBy(() -> finding(dagger, new Find("dagger", 2.0)))
                .hasMessageContaining("dagger is listed twice");
        assertThatThrownBy(() -> finding(new Find("vorpal-sword", 1.0))).hasMessageContaining("vorpal-sword");
        assertThatThrownBy(() -> finding(new Find("dagger", 1.0, 3))).hasMessageContaining("one at a time");
        assertThatThrownBy(() -> new Find("dagger", 0.5)).hasMessageContaining("at least 1");
    }

    private static SpawnTable finding(Find... finds) {
        return new SpawnTable(new Quarters(
                Map.of(Rarity.COMMON, List.of("jackal")), Map.of(Rarity.COMMON, List.of(finds))));
    }
}
