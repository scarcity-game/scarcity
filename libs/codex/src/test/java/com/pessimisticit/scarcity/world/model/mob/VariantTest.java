package com.pessimisticit.scarcity.world.model.mob;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import com.pessimisticit.scarcity.world.model.Progression;
import com.pessimisticit.scarcity.world.model.WorldJson;
import com.pessimisticit.scarcity.world.model.rules.Spawned;
import java.util.List;
import java.util.SplittableRandom;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

/** Mobs of another level and build than their species (docs/creatures.md, "Variants"). */
class VariantTest {

    private static Species species(String prototype) {
        return Mobs.standard().prototype(prototype).orElseThrow();
    }

    private static List<Variant> drawn(String prototype, double meant, double maxRadius) {
        SplittableRandom rng = new SplittableRandom(1);
        return IntStream.range(0, 2000)
                .mapToObj(_ -> Variant.draw(rng, species(prototype), meant, maxRadius)).toList();
    }

    private static double meanLevel(List<Variant> variants) {
        return variants.stream().mapToDouble(Variant::level).average().orElseThrow();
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
    void everySpeciesCanBeMadeAtEitherEndOfItsRangeAndIsTougherAtTheTop() {
        Mobs.standard().all().values().forEach(species -> {
            assertThat(species.mostLevel()).isLessThanOrEqualTo(Progression.MAX_LEVEL);
            for (Build build : Build.values()) {
                Species weak = new Variant(species, species.leastLevel(), build).entity();
                Species mighty = new Variant(species, species.mostLevel(), build).entity();
                assertThat(weak.maxHp()).as(species.name()).isLessThan(mighty.maxHp());
                assertThat(weak.hp()).as(species.name()).isEqualTo(weak.maxHp());
                assertThat(weak.speed()).as("its level doesn't change how fast it is").isEqualTo(mighty.speed());
            }
        });
    }

    @Test
    void itsLevelLeansTowardItsFloorsAndStaysInItsRange() {
        Species orc = species("orc");
        double own = orc.attributes().level();
        List<Variant> shallow = drawn("orc", own / 3, 10.0);
        List<Variant> home = drawn("orc", own, 10.0);
        List<Variant> deep = drawn("orc", own * 3, 10.0);
        assertThat(meanLevel(shallow)).isLessThan(0.8 * own);
        assertThat(meanLevel(home)).isCloseTo(own, within(0.05 * own));
        assertThat(meanLevel(deep)).isGreaterThan(1.25 * own);
        assertThat(List.of(shallow, home, deep)).allSatisfy(variants -> assertThat(variants).allSatisfy(variant ->
                assertThat(variant.level()).isBetween(orc.leastLevel() - 1e-9, orc.mostLevel() + 1e-9)));
    }

    @Test
    void atHomeMostHaveNoWordForTheirStrengthOrBuild() {
        List<Variant> home = drawn("orc", species("orc").attributes().level(), 10.0);
        long plain = home.stream().filter(variant -> variant.name().equals("orc")).count();
        assertThat(plain / (double) home.size()).isBetween(0.5, 0.95);
    }

    @Test
    void itsNameSaysHowStrongAndHowBigItIsForItsSpecies() {
        Species goblin = species("goblin");
        assertThat(new Variant(goblin, goblin.mostLevel(), Build.HUGE).entity().name())
                .isEqualTo("mighty huge goblin");
        assertThat(new Variant(goblin, goblin.leastLevel(), Build.USUAL).name()).isEqualTo("weak goblin");
        Species deepest = species("archdemon");
        assertThat(new Variant(deepest, deepest.mostLevel(), Build.USUAL).name()).isEqualTo("mighty archdemon");
    }

    @Test
    void aHugeOneThatWouldNotFitIsAUsualOne() {
        double radius = species("orc").radius();
        assertThat(drawn("orc", 6.0, radius)).noneMatch(variant -> variant.build() == Build.HUGE)
                .anyMatch(variant -> variant.build() == Build.TINY);
    }

    @Test
    void theMobMadeFromItKeepsItsNameAndItsHpFollowsTheLevelDrawnForIt() {
        Species orc = species("orc");
        Species strong = new Variant(orc, orc.mostLevel(), Build.USUAL).entity();
        Species made = (Species) new Spawned(new SplittableRandom(3)).varied(strong);
        assertThat(made.name()).isEqualTo("mighty orc");
        assertThat(made.prototype()).isEqualTo("orc");
        assertThat(made.attributes().level()).isNotEqualTo(strong.attributes().level())
                .isCloseTo(strong.attributes().level(), within(0.25 * strong.attributes().level()));
        double share = made.attributes().level() / strong.attributes().level();
        assertThat(made.maxHp()).isCloseTo(share * strong.maxHp(), within(0.03 * strong.maxHp()));
    }
}
