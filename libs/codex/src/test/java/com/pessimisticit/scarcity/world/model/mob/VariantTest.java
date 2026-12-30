package com.pessimisticit.scarcity.world.model.mob;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import com.pessimisticit.scarcity.world.model.Content;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Equipment;
import com.pessimisticit.scarcity.world.model.Uses;
import com.pessimisticit.scarcity.world.model.WorldJson;
import com.pessimisticit.scarcity.world.model.rules.SpawnTable;
import com.pessimisticit.scarcity.world.model.rules.Spawned;
import java.util.List;
import java.util.SplittableRandom;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

/** Mobs of another build than their species, and enchanted ones (docs/creatures.md, "Variants"). */
class VariantTest {

    private static Species species(String prototype) {
        return Mobs.standard().prototype(prototype).orElseThrow();
    }

    private static List<Variant> drawn(String prototype, double maxRadius) {
        SplittableRandom rng = new SplittableRandom(1);
        return IntStream.range(0, 2000)
                .mapToObj(_ -> Variant.draw(rng, species(prototype), maxRadius, 0.0)).toList();
    }

    @Test
    void everySpeciesIsAsItsPrototypeAtItsOwnLevel() {
        Mobs.standard().all().values().forEach(species -> {
            Variant usual = Variant.usual(species);
            assertThat(usual.name()).isEqualTo(species.name());
            assertThat(WorldJson.MODEL.toJson(usual.entity())).isEqualTo(WorldJson.MODEL.toJson(species));
        });
    }

    @Test
    void itsNameSaysHowBigItIsForItsSpeciesAndItsLevelIsItsSpecies() {
        Species goblin = species("goblin");
        for (Build build : Build.values()) {
            Species made = new Variant(goblin, build, null).entity();
            assertThat(made.name()).isEqualTo((build.word() + " goblin").strip());
            assertThat(made.attributes().level()).isEqualTo(goblin.attributes().level());
            assertThat(made.hp()).isEqualTo(made.maxHp());
        }
    }

    @Test
    void twoOfAKindDifferOnlyInTheirMass() {
        SplittableRandom rng = new SplittableRandom(3);
        Mobs.standard().all().values().forEach(species -> {
            Entity one = new Spawned(rng).varied(species);
            Entity other = new Spawned(rng).varied(species);
            assertThat(one.mass()).as(species.name()).isNotEqualTo(other.mass());
            assertThat(one.withMass(1.0)).as(species.name()).isEqualTo(other.withMass(1.0));
        });
    }

    @Test
    void aHugeOneThatWouldNotFitIsAUsualOne() {
        double radius = species("orc").radius();
        assertThat(drawn("orc", radius)).noneMatch(variant -> variant.build() == Build.HUGE)
                .anyMatch(variant -> variant.build() == Build.TINY);
    }

    @Test
    void enchantedOnesAreRareHaveNoneOnTheFirstFloorAndSayItInTheirName() {
        SpawnTable dungeon = SpawnTable.of(SpawnTable.DUNGEON);
        for (int depth : List.of(0, 4, 16)) {
            SplittableRandom rng = new SplittableRandom(depth);
            List<Variant> variants = IntStream.range(0, 4000).mapToObj(_ -> dungeon.draw(rng, depth, 10.0)).toList();
            List<Variant> enchanted = variants.stream().filter(each -> each.mobEnchantment() != null).toList();
            assertThat(enchanted.size() / 4000.0).as("floor " + depth)
                    .isCloseTo(dungeon.dungeonBranch().enchantedMobs(depth), within(0.02));
            assertThat(enchanted).allSatisfy(each ->
                    assertThat(each.entity().name()).endsWith("(" + each.mobEnchantment().word() + ")"));
        }
        assertThat(dungeon.dungeonBranch().enchantedMobs(0)).isZero();
    }

    @Test
    void everyKindWorksOnAMobFromTheStartReadsBackAndMakesItsDeathWorthItsShare() {
        Species goblin = species("goblin");
        double usual = Variant.usual(goblin).worth();
        for (MobEnchantment kind : Content.get().mobEnchantments()) {
            Variant variant = new Variant(goblin, Build.USUAL, kind);
            Species made = (Species) new Spawned(new SplittableRandom(5)).varied(variant.entity());
            assertThat(made.working(0.0).size() + (made.left(Uses.Use.ABSORB, 0.0) > 0 ? 1 : 0)).as(kind.word())
                    .isPositive();
            assertThat(WorldJson.MODEL.fromJson(WorldJson.MODEL.toJson(made), Entity.class)).isEqualTo(made);
            assertThat(variant.worth()).as(kind.word()).isCloseTo(kind.worth() * usual, within(1e-9));
            assertThat(new Equipment(made, List.of()).refreshed(7.0).enchantments()).as("no item takes it away")
                    .isEqualTo(made.enchantments());
        }
    }
}
