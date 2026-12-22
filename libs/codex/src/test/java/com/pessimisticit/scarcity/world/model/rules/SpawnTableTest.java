package com.pessimisticit.scarcity.world.model.rules;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;

import com.pessimisticit.scarcity.world.model.Prototypes;
import com.pessimisticit.scarcity.world.model.Quality;
import com.pessimisticit.scarcity.world.model.mob.Mobs;
import com.pessimisticit.scarcity.world.model.mob.Species;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.SplittableRandom;
import org.junit.jupiter.api.Test;

/** What lives on each floor (#1507): the weights' shape, and the main dungeon as the game has it. */
class SpawnTableTest {

    private static final SpawnTable DUNGEON = SpawnTable.of(SpawnTable.DUNGEON);

    /** A branch of {@code mobs} with every home on {@code home}. */
    private record OneHome(double home, Map<Rarity, List<String>> mobs) implements DungeonBranch {

        @Override
        public String name() {
            return "one-home";
        }

        @Override
        public double squareMetresPerMob() {
            return 100.0;
        }

        @Override
        public double homeFloor(Species species) {
            return home;
        }
    }

    /** Rats common and jackals rare, both at home on floor 4: two species that differ in rarity alone. */
    private static final SpawnTable ON_FOUR = new SpawnTable(new OneHome(4.0,
            Map.of(Rarity.COMMON, List.of("giant-rat"), Rarity.RARE, List.of("jackal"))));

    @Test
    void onAFloorThatSuitsThemAlikeTheChanceIsTheRarity() {
        Map<String, Double> chances = ON_FOUR.chances(3);
        assertThat(chances.get("giant-rat")).isCloseTo(10.0 / 10.5, within(1e-12));
        assertThat(chances.get("jackal")).isCloseTo(0.5 / 10.5, within(1e-12));
    }

    @Test
    void aSpeciesIsLikeliestAtHomeAndLingersDeeperThanItStraysUp() {
        double home = ON_FOUR.weights(3, 1.0).get("giant-rat");
        double twiceAsDeep = ON_FOUR.weights(7, 1.0).get("giant-rat");
        double halfAsDeep = ON_FOUR.weights(1, 1.0).get("giant-rat");
        assertThat(home).isEqualTo(10.0);
        assertThat(twiceAsDeep).isLessThan(home).isGreaterThan(halfAsDeep);
        assertThat(halfAsDeep).as("rare up there, never impossible").isPositive();
    }

    @Test
    void theHomeFloorFollowsTheMobsLevel() {
        DungeonBranch main = DUNGEON.dungeonBranch();
        assertThat(main.homeFloor(Mobs.prototype("giant-rat").orElseThrow())).as("level 0.5, held to the first floor")
                .isEqualTo(1.0);
        assertThat(main.homeFloor(Mobs.prototype("goblin").orElseThrow())).isEqualTo(4.0);
        assertThat(main.homeFloor(Mobs.prototype("ogre").orElseThrow())).isEqualTo(13.0);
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
        assertThatThrownBy(() -> SpawnTable.of("crypt")).hasMessageContaining("unknown 'crypt'");
    }

    private static SpawnTable listing(String... species) {
        return new SpawnTable(new OneHome(1.0, Map.of(Rarity.COMMON, List.of(species))));
    }
}
