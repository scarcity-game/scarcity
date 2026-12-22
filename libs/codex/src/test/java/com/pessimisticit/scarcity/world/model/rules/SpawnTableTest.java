package com.pessimisticit.scarcity.world.model.rules;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;

import com.pessimisticit.scarcity.world.model.Prototypes;
import com.pessimisticit.scarcity.world.model.Quality;
import com.pessimisticit.scarcity.world.model.mob.Mobs;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.SplittableRandom;
import org.junit.jupiter.api.Test;

/** What lives on each floor (#1507): the weights' shape, and the main dungeon as the game has it. */
class SpawnTableTest {

    private static final SpawnTable DUNGEON = SpawnTable.of(SpawnTable.DUNGEON);

    /** Rats common and jackals rare, both at home on floor 4: two species that differ in commonness alone. */
    private static SpawnTable table(Map<String, Double> homeFloors) {
        return new SpawnTable(100.0, 2.0, 0.3, 0.6,
                List.of(new SpawnTable.Commonness("common", 9.0, List.of("giant-rat")),
                        new SpawnTable.Commonness("rare", 1.0, List.of("jackal"))),
                homeFloors, 1.0, List.of());
    }

    @Test
    void onAFloorThatSuitsThemAlikeTheChanceIsTheCommonness() {
        Map<String, Double> chances = table(Map.of("giant-rat", 4.0, "jackal", 4.0)).chances(3);
        assertThat(chances.get("giant-rat")).isCloseTo(0.9, within(1e-12));
        assertThat(chances.get("jackal")).isCloseTo(0.1, within(1e-12));
    }

    @Test
    void aSpeciesIsLikeliestAtHomeAndLingersDeeperThanItStraysUp() {
        SpawnTable table = table(Map.of("giant-rat", 4.0));
        double home = table.weights(3, 1.0).get("giant-rat");
        double twiceAsDeep = table.weights(7, 1.0).get("giant-rat");
        double halfAsDeep = table.weights(1, 1.0).get("giant-rat");
        assertThat(home).isEqualTo(9.0);
        assertThat(twiceAsDeep).isLessThan(home).isGreaterThan(halfAsDeep);
        assertThat(halfAsDeep).as("rare up there, never impossible").isPositive();
    }

    @Test
    void theHomeFloorFollowsTheLevelUnlessTheTableNamesOne() {
        SpawnTable table = table(Map.of("jackal", 6.0));
        assertThat(table.homeFloor("giant-rat")).as("level 0.5, held to the first floor").isEqualTo(1.0);
        assertThat(table.homeFloor("jackal")).isEqualTo(6.0);
        assertThat(DUNGEON.homeFloor("troll")).isGreaterThan(DUNGEON.homeFloor("ogre"));
    }

    @Test
    void aSpeciesTooBigIsNeverDrawn() {
        double ogre = Prototypes.get("ogre").radius();
        SplittableRandom rng = new SplittableRandom(1);
        for (int i = 0; i < 500; i++) {
            assertThat(Prototypes.get(DUNGEON.draw(rng, 30, ogre)).radius()).isLessThanOrEqualTo(ogre);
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
        assertThat(DUNGEON.chances(0)).containsOnlyKeys(Mobs.all().keySet());
        for (int depth = 0; depth < 25; depth++) {
            assertThat(DUNGEON.chances(depth).values().stream().filter(chance -> chance >= 0.03).count())
                    .as("species seen often on floor " + (depth + 1)).isGreaterThanOrEqualTo(6);
            assertThat(DUNGEON.chances(depth).values()).as("none has floor " + (depth + 1) + " to itself")
                    .allMatch(chance -> chance < 0.25);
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
        assertThatThrownBy(() -> table(Map.of("wolf", 2.0))).hasMessageContaining("wolf is not in the branch");
        assertThatThrownBy(() -> SpawnTable.of("crypt")).hasMessageContaining("unknown 'crypt'");
    }

    private static SpawnTable listing(String... species) {
        return new SpawnTable(100.0, 2.0, 0.3, 0.6,
                List.of(new SpawnTable.Commonness("common", 1.0, List.of(species))), Map.of(), 1.0, List.of());
    }
}
