package com.pessimisticit.scarcity.combat;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import com.pessimisticit.scarcity.world.model.Attributes;
import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.Draw;
import com.pessimisticit.scarcity.world.model.Draws;
import com.pessimisticit.scarcity.world.model.WeaponStats;
import java.util.random.RandomGeneratorFactory;
import java.util.stream.DoubleStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** Strength shortens the damage draw below its mode, dexterity lengthens it above, by the weapon's shares. */
class DamageTailsTest {

    private static final double SD = MeleeAttack.DAMAGE_SD;

    /** The draw of one with {@code strength} and {@code dexterity} and a weapon of {@code finesse}. */
    private static DamageRoll roll(double strength, double dexterity, double finesse) {
        WeaponStats weapon = new WeaponStats("swords", 3.0, DamageTypes.SLASHING, 1.0, 0.5, 1.0, finesse, null);
        Attributes attributes = new Attributes(1.0, strength, dexterity, 1.0);
        return DamageRoll.of(new Handling(attributes, weapon).force(1.0), 1.0);
    }

    @ParameterizedTest
    @CsvSource({"0.5, 30", "4, 1", "40, 0.5"})
    void aStrengthWeaponOnlyShortensTheLeft(double strength, double dexterity) {
        DamageRoll roll = roll(strength, dexterity, 0.0);
        assertThat(roll.right()).isCloseTo(SD * roll.mode(), within(1e-12));
        assertThat(roll.left()).isCloseTo(SD * roll.mode() / (1 + Math.log1p(strength / 4)), within(1e-12));
        assertThat(roll.mean()).isGreaterThan(roll.mode());
    }

    @ParameterizedTest
    @CsvSource({"30, 0.5", "1, 4", "0.5, 40"})
    void aDexterityWeaponOnlyLengthensTheRight(double strength, double dexterity) {
        DamageRoll roll = roll(strength, dexterity, 1.0);
        assertThat(roll.left()).isCloseTo(SD * roll.mode(), within(1e-12));
        assertThat(roll.right()).isCloseTo(SD * roll.mode() * (1 + Math.log1p(dexterity / 4)), within(1e-12));
        assertThat(roll.mean()).isGreaterThan(roll.mode());
    }

    @Test
    void eachWorksByItsShareAndTheLikeliestDamageIsWhatItWas() {
        DamageRoll split = roll(8.0, 8.0, 0.25);
        assertThat(split.mode()).isCloseTo(3.0 * (1 + Math.log1p(8.0 / 4)), within(1e-12));
        assertThat(split.left()).isCloseTo(SD * split.mode() / (1 + Math.log1p(6.0 / 4)), within(1e-12));
        assertThat(split.right()).isCloseTo(SD * split.mode() * (1 + Math.log1p(2.0 / 4)), within(1e-12));
    }

    @Test
    void oneWithNoAttributesDrawsTheSameBothWays() {
        MeleeAttack.Force force = new Handling(null, Arms.FIST).force(1.0);
        assertThat(force.left()).isEqualTo(SD).isEqualTo(force.right());
        assertThat(DamageRoll.of(force, 1.0).mean()).isEqualTo(force.mode());
    }

    @ParameterizedTest
    @CsvSource({"20, 1, 0", "1, 20, 1", "10, 10, 0.5"})
    void theMeanAndTheShareBelowTheModeAreWhatManyDrawsComeTo(double strength, double dexterity, double finesse) {
        DamageRoll roll = roll(strength, dexterity, finesse);
        Draws draws = new Draws(RandomGeneratorFactory.of("L64X128MixRandom").create(1484));
        int count = 200_000;
        double[] values = DoubleStream.generate(() -> draws.splitGaussian(roll.mode(), roll.left(), roll.right(),
                new Draw.Truncate(roll.min(), roll.max())).value()).limit(count).toArray();
        double below = (double) DoubleStream.of(values).filter(value -> value < roll.mode()).count() / count;
        assertThat(DoubleStream.of(values).min().orElseThrow()).isNotNegative();
        // 5 standard errors.
        assertThat(DoubleStream.of(values).average().orElseThrow())
                .isCloseTo(roll.mean(), within(5 * roll.right() / Math.sqrt(count)));
        assertThat(below).isCloseTo(roll.left() / (roll.left() + roll.right()), within(5 * 0.5 / Math.sqrt(count)));
    }
}
