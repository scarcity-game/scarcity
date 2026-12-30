package com.pessimisticit.scarcity.combat;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import com.pessimisticit.scarcity.world.model.Attributes;
import com.pessimisticit.scarcity.world.model.Creature;
import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Position;
import com.pessimisticit.scarcity.world.model.Prototypes;
import com.pessimisticit.scarcity.world.model.WeaponStats;
import com.pessimisticit.scarcity.world.model.rules.DiscoverSkill;
import com.pessimisticit.scarcity.world.model.rules.EffectCall;
import com.pessimisticit.scarcity.world.model.rules.FakeContext;
import com.pessimisticit.scarcity.world.model.rules.Noise;
import com.pessimisticit.scarcity.world.model.rules.ScriptedRandom;
import com.pessimisticit.scarcity.world.model.rules.TestArea;
import java.util.Map;
import java.util.Optional;
import java.util.random.RandomGenerator;
import java.util.random.RandomGeneratorFactory;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/** A hit is crushing when its accuracy, with a little luck, beats twice the evasion. */
class CrushingTest {

    private static final String STRIKER = "entity:00000000-0000-4000-8000-000000000020";
    private static final String TARGET = "entity:00000000-0000-4000-8000-000000000021";
    private static final MeleeAttack ATTACK =
            new MeleeAttack(Damage.INSTANCE, DiscoverSkill.INSTANCE, Noise.INSTANCE);

    /** One who hits another like it half the time when {@code accuracy} is 1. */
    private static Entity goblin(double accuracy) {
        return ((Creature) Prototypes.standard().get("goblin").withPosition(new Position(5.0, 4.0))
                .withRadius(MeleeAttack.REFERENCE_RADIUS).withAttributes(new Attributes(1.0, 4.0, 5.0, 1.0))
                .withSkills(Map.of()))
                .withNaturalWeapon(new WeaponStats("unarmed", 2.0, DamageTypes.SLASHING, accuracy, 0.3, 1.5, null,
                        null));
    }

    private static FakeContext fight(double accuracy, RandomGenerator rng) {
        return new FakeContext(TestArea.ROOM, Map.of(STRIKER, goblin(accuracy), TARGET, goblin(1.0)), rng);
    }

    /** What a blow {@code accuracy} times as accurate as its target evades, that draws {@code value}, comes to. */
    private static FakeContext struck(double accuracy, double value) {
        double luck = (value - Math.log(accuracy)) / MeleeAttack.HIT_SD;
        FakeContext ctx = fight(accuracy, new ScriptedRandom().normal(luck));
        ATTACK.run(new MeleeAttack.Params(STRIKER, TARGET), ctx);
        return ctx;
    }

    private static Optional<Damage.Params> damage(FakeContext ctx) {
        return ctx.triggered.stream().map(EffectCall::params)
                .filter(Damage.Params.class::isInstance).map(Damage.Params.class::cast).findFirst();
    }

    @ParameterizedTest
    @CsvSource({"1.0, 0.001", "1.0, 1.469", "2.0, 0.692", "3.0, 0.237"})
    void aHitUpToItsThresholdIsPlain(double accuracy, double drawn) {
        FakeContext ctx = struck(accuracy, drawn);
        MeleeAttack.Result result = (MeleeAttack.Result) ctx.result;
        assertThat(result.hit()).isTrue();
        assertThat(result.crushing()).isNull();
        assertThat(damage(ctx).orElseThrow().mode()).isEqualTo(result.force().mode());
    }

    @ParameterizedTest
    @CsvSource({"1.0, 1.471", "2.0, 0.694", "3.0, 0.239", "4.0, 0.001"})
    void aHitOverItDoesHalfAsMuchAgain(double accuracy, double drawn) {
        FakeContext ctx = struck(accuracy, drawn);
        MeleeAttack.Result result = (MeleeAttack.Result) ctx.result;
        assertThat(result.crushing()).isTrue();
        assertThat(damage(ctx).orElseThrow().mode()).isEqualTo(1.5 * result.force().mode());
        assertThat(damage(ctx).orElseThrow().left())
                .isCloseTo(1.5 * result.force().left() * result.force().mode(), within(1e-12));
    }

    @Test
    void equalsSeldomCrushAndTwiceTheAccuracyDoesHalfTheTime() {
        assertThat(crushing(1.0)).isStrictlyBetween(0.01, 0.02);
        assertThat(crushing(2.0)).isCloseTo(0.5, within(1e-6));
        assertThat(crushing(4.0)).as("every hit").isEqualTo(odds(4.0).chance());
    }

    private static double crushing(double accuracy) {
        return odds(accuracy).crushing().chance();
    }

    private static StrikeOdds.Hit odds(double accuracy) {
        return StrikeOdds.of(fight(accuracy, new ScriptedRandom()), STRIKER, TARGET).hit();
    }

    @ParameterizedTest
    @ValueSource(doubles = {1.0, 4.0})
    void aMissIsNotCrushing(double accuracy) {
        FakeContext ctx = struck(accuracy, -0.001);
        assertThat(((MeleeAttack.Result) ctx.result).hit()).isFalse();
        assertThat(((MeleeAttack.Result) ctx.result).crushing()).isNull();
        assertThat(damage(ctx)).isEmpty();
    }

    @Test
    void theOddsAreWhatManyBlowsComeTo() {
        RandomGenerator rng = RandomGeneratorFactory.of("L64X128MixRandom").create(1484);
        StrikeOdds odds = StrikeOdds.of(fight(1.4, rng), STRIKER, TARGET);
        int count = 20_000;
        int hits = 0;
        int crushing = 0;
        double taken = 0;
        for (int i = 0; i < count; i++) {
            FakeContext ctx = fight(1.4, rng);
            ATTACK.run(new MeleeAttack.Params(STRIKER, TARGET), ctx);
            crushing += ((MeleeAttack.Result) ctx.result).crushing() == null ? 0 : 1;
            Optional<Damage.Params> damage = damage(ctx);
            if (damage.isPresent()) {
                hits++;
                Damage.INSTANCE.run(damage.get(), ctx);
                taken += ((Damage.Result) ctx.result).taken();
            }
        }
        assertThat((double) hits / count).isCloseTo(odds.hit().chance(), within(0.012));
        assertThat((double) crushing / count).isCloseTo(odds.hit().crushing().chance(), within(0.012));
        assertThat(taken / hits).isCloseTo(odds.damage().mean(), within(0.01 * odds.damage().mean()));
        assertThat(odds.damage().mean()).isGreaterThan(odds.damage().plain().mean());
    }
}
