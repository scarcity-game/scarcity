package com.pessimisticit.scarcity.world.model.rules;

import static org.assertj.core.api.Assertions.assertThat;

import com.pessimisticit.scarcity.world.model.GameSeed;
import com.pessimisticit.scarcity.world.model.Item;
import com.pessimisticit.scarcity.world.model.Quality;
import com.pessimisticit.scarcity.world.model.item.Equippable;
import com.pessimisticit.scarcity.world.model.mob.Mobs;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.SplittableRandom;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;

/** The game's wings (#1642): which a game has, and what lives and lies in them. */
class DungeonTest {

    private static final Dungeon DUNGEON = Dungeon.standard();

    /** The depths of the areas of a wing, by the depth it is entered from. */
    private static final Map<Integer, List<Integer>> DEPTHS = Map.of(4, List.of(5), 8, List.of(9, 10, 11, 12),
            12, List.of(13, 14, 15, 16, 17, 18, 19, 20));

    private static GameSeed seed(int value) {
        return new GameSeed(value, "abc123");
    }

    @Test
    void everyGameHasTwoWingsOnFloorsFourEightAndTwelveNoneTwiceAndAlwaysTheSame() {
        Set<List<DungeonBranch>> plans = new HashSet<>();
        for (int value = 0; value < 200; value++) {
            List<DungeonBranch> all = new ArrayList<>();
            for (int depth = 0; depth <= 16; depth++) {
                List<DungeonBranch> wings = DUNGEON.wingsFrom(depth, seed(value));
                int entrance = depth;
                assertThat(wings).as("floor " + depth).hasSize(DEPTHS.containsKey(depth) ? 2 : 0)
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

    private static double stray(Map<Rarity, List<String>> mobs, Map<String, Double> chances) {
        return mobs.get(Rarity.STRAY).stream().mapToDouble(chances::get).sum();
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
}
