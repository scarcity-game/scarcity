package com.pessimisticit.scarcity.combat;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;

import com.pessimisticit.scarcity.world.model.Amount;
import com.pessimisticit.scarcity.world.model.Attributes;
import com.pessimisticit.scarcity.world.model.Creature;
import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.Draw;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Item;
import com.pessimisticit.scarcity.world.model.ItemTemplate;
import com.pessimisticit.scarcity.world.model.Player;
import com.pessimisticit.scarcity.world.model.Position;
import com.pessimisticit.scarcity.world.model.Prototypes;
import com.pessimisticit.scarcity.world.model.WeaponStats;
import com.pessimisticit.scarcity.world.model.Wielding;
import com.pessimisticit.scarcity.world.model.item.Weapon;
import com.pessimisticit.scarcity.world.model.rules.DiscoverSkill;
import com.pessimisticit.scarcity.world.model.rules.EffectCall;
import com.pessimisticit.scarcity.world.model.rules.FakeContext;
import com.pessimisticit.scarcity.world.model.rules.Heal;
import com.pessimisticit.scarcity.world.model.rules.Noise;
import com.pessimisticit.scarcity.world.model.rules.Proc;
import com.pessimisticit.scarcity.world.model.rules.ScriptedRandom;
import com.pessimisticit.scarcity.world.model.rules.TestArea;
import java.util.List;
import java.util.Map;
import java.util.SplittableRandom;
import java.util.random.RandomGenerator;
import java.util.random.RandomGeneratorFactory;
import org.junit.jupiter.api.Test;

/** What a weapon's procs do to a hit, and which of them are drawn. */
class ProcsTest {

    private static final String STRIKER = "entity:00000000-0000-4000-8000-000000000020";
    private static final String TARGET = "entity:00000000-0000-4000-8000-000000000021";
    private static final MeleeAttack ATTACK =
            new MeleeAttack(Damage.INSTANCE, DiscoverSkill.INSTANCE, Noise.INSTANCE);
    private static final WeaponStats SWORD =
            new WeaponStats("swords", 2.0, DamageTypes.SLASHING, 1.0, 0.3, 1.5, 0.5, null);
    private static final WeaponStats CRITTING = SWORD.withProcs(Map.of(Crit.NAME, 0.1));

    private static Entity body(Creature creature, WeaponStats weapon) {
        return ((Creature) creature.withPosition(new Position(5.0, 4.0)).withRadius(MeleeAttack.REFERENCE_RADIUS)
                .withSpeed(1.0).withDamageable(true).withHp(50.0).withMaxHp(50.0)
                .withAttributes(new Attributes(1.0, 4.0, 5.0, 1.0))
                .withSkills(Map.of())).withWielding(new Wielding(weapon, 1000.0));
    }

    private static Entity player(WeaponStats weapon) {
        return body(new Player("human", "hero"), weapon);
    }

    private static Entity mob(WeaponStats weapon) {
        return body((Creature) Prototypes.standard().get("goblin"), weapon);
    }

    private static FakeContext fight(Entity striker, RandomGenerator rng) {
        return new FakeContext(TestArea.ROOM, Map.of(STRIKER, striker, TARGET, mob(SWORD)), rng);
    }

    /** A blow that draws {@code luck} for its hit and {@code uniforms} for its procs, all of them used. */
    private static FakeContext struck(Entity striker, double luck, double... uniforms) {
        ScriptedRandom rng = new ScriptedRandom().normal(luck).uniform(uniforms);
        FakeContext ctx = fight(striker, rng);
        ATTACK.run(new MeleeAttack.Params(STRIKER, TARGET), ctx);
        assertThat(rng.left()).isZero();
        return ctx;
    }

    private static MeleeAttack.Result result(FakeContext ctx) {
        return (MeleeAttack.Result) ctx.result;
    }

    private static Damage.Params damage(FakeContext ctx) {
        return ctx.triggered.stream().map(EffectCall::params).filter(Damage.Params.class::isInstance)
                .map(Damage.Params.class::cast).findFirst().orElseThrow();
    }

    @Test
    void aPlayersCritDoesDoubleDamageAndIsLoggedWithItsChance() {
        FakeContext ctx = struck(player(CRITTING), 0.5, 0.0999);
        assertThat(result(ctx).procs()).containsExactly("crit");
        assertThat(result(ctx).crushing()).isNull();
        assertThat(damage(ctx).mode()).isEqualTo(2.0 * result(ctx).force().mode());
        assertThat(damage(ctx).right())
                .isCloseTo(2.0 * result(ctx).force().right() * result(ctx).force().mode(), within(1e-12));
        assertThat(ctx.draws).extracting(FakeContext.Drawn::forWhat).containsExactly("hit", "crit");
        assertThat(ctx.draws.getLast().draw()).isEqualTo(new Draw.Bernoulli(0.1, 0.0999, true));
    }

    @Test
    void aHitThatDoesNotCritIsPlainAndItsDrawIsLoggedToo() {
        FakeContext ctx = struck(player(CRITTING), 0.5, 0.1);
        assertThat(result(ctx).procs()).isNull();
        assertThat(damage(ctx).mode()).isEqualTo(result(ctx).force().mode());
        assertThat(ctx.draws.getLast().draw()).isEqualTo(new Draw.Bernoulli(0.1, 0.1, false));
    }

    @Test
    void aCrushingCritDoesThreeTimesTheDamage() {
        FakeContext ctx = struck(player(CRITTING), 3.0, 0.0);
        assertThat(result(ctx).crushing()).isTrue();
        assertThat(damage(ctx).mode()).isCloseTo(3.0 * result(ctx).force().mode(), within(1e-12));
    }

    @Test
    void aMissAndAWeaponWithoutProcsDrawNone() {
        assertThat(struck(player(CRITTING), -3.0).draws).hasSize(1);
        assertThat(struck(player(SWORD), 0.5).draws).hasSize(1);
    }

    @Test
    void aMobNeverCritsAndDrawsNothingForItWhateverItHolds() {
        FakeContext ctx = struck(mob(CRITTING), 0.5);
        assertThat(result(ctx).hit()).isTrue();
        assertThat(result(ctx).procs()).isNull();
        assertThat(ctx.draws).extracting(FakeContext.Drawn::forWhat).containsExactly("hit");
        StrikeOdds.Wound wound = StrikeOdds.of(ctx, STRIKER, TARGET).damage();
        assertThat(wound.procs()).isEmpty();
        assertThat(wound).isEqualTo(StrikeOdds.of(fight(mob(SWORD), new ScriptedRandom()), STRIKER, TARGET).damage());
    }

    @Test
    void theOddsAreWhatManyBlowsComeTo() {
        RandomGenerator rng = RandomGeneratorFactory.of("L64X128MixRandom").create(1484);
        Entity striker = player(SWORD.withProcs(Map.of(Crit.NAME, 0.1)));
        StrikeOdds odds = StrikeOdds.of(fight(striker, rng), STRIKER, TARGET);
        int hits = 0;
        int crits = 0;
        double taken = 0;
        for (int i = 0; i < 40_000; i++) {
            FakeContext ctx = fight(striker, rng);
            ATTACK.run(new MeleeAttack.Params(STRIKER, TARGET), ctx);
            if (result(ctx).hit()) {
                hits++;
                crits += result(ctx).procs() == null ? 0 : 1;
                Damage.INSTANCE.run(damage(ctx), ctx);
                taken += ((Damage.Result) ctx.result).taken();
            }
        }
        assertThat(odds.damage().procs()).containsExactly(new Proc.Odds("crit", 0.1, 2.0));
        assertThat((double) crits / hits).isCloseTo(0.1, within(0.01));
        assertThat(taken / hits).isCloseTo(odds.damage().mean(), within(0.01 * odds.damage().mean()));
    }

    @Test
    void aThrownWeaponKeepsItsProcsAndAThingThatIsNoneHasNone() {
        Item dagger = new ItemTemplate("dagger").make(new SplittableRandom(7));
        assertThat(new Missile(player(SWORD), dagger).weapon().procs())
                .isEqualTo(((Weapon) dagger).weapon().procs()).isNotEmpty();
        Item dart = new ItemTemplate("dart").make(new SplittableRandom(7));
        assertThat(new Missile(player(SWORD), dart).weapon().procs()).isEmpty();
    }

    /** A brand that works for all, and heals its striker. */
    private static final class Leech implements Proc {
        @Override
        public String name() {
            return "leech";
        }

        @Override
        public boolean worksFor(Entity striker) {
            return true;
        }

        @Override
        public List<EffectCall<?>> effects(String source, String target) {
            return List.of(Heal.INSTANCE.call(new Heal.Params(source, new Amount(1.0, 0.0))));
        }
    }

    @Test
    void aBrandIsOneMoreProcThatSetsOffItsEffectsAfterTheDamage() {
        Procs procs = new Procs(List.of(new Crit(), new Leech()));
        Attack attack = new Attack(Damage.INSTANCE, DiscoverSkill.INSTANCE, procs, true);
        WeaponStats branded = SWORD.withProcs(Map.of("leech", 0.5, Crit.NAME, 0.1));
        FakeContext ctx = fight(player(branded), new ScriptedRandom().normal(0.5).uniform(0.05, 0.4));
        assertThat(attack.run(STRIKER, TARGET, branded, ctx).procs()).containsExactly("crit", "leech");
        assertThat(ctx.triggered.subList(ctx.triggered.size() - 2, ctx.triggered.size()))
                .extracting(call -> call.effect().name()).containsExactly("damage", "heal");
        assertThat(Procs.averageDamage(procs.odds(player(branded), branded))).isCloseTo(1.1, within(1e-12));
    }

    @Test
    void aProcNobodyKnowsIsAnError() {
        FakeContext ctx = fight(player(SWORD.withProcs(Map.of("sneeze", 0.5))), new ScriptedRandom().normal(0.5));
        assertThatThrownBy(() -> ATTACK.run(new MeleeAttack.Params(STRIKER, TARGET), ctx))
                .hasMessageContaining("unknown proc 'sneeze'");
    }
}
