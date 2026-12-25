package com.pessimisticit.scarcity.combat;

import static com.pessimisticit.scarcity.world.model.rules.TestArea.ORBITER;
import static com.pessimisticit.scarcity.world.model.rules.TestArea.PILLAR;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import com.pessimisticit.scarcity.world.model.Controller;
import com.pessimisticit.scarcity.world.model.Creature;
import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Healing;
import com.pessimisticit.scarcity.world.model.Position;
import com.pessimisticit.scarcity.world.model.Progression;
import com.pessimisticit.scarcity.world.model.Protection;
import com.pessimisticit.scarcity.world.model.Prototypes;
import com.pessimisticit.scarcity.world.model.WorldJson;
import com.pessimisticit.scarcity.world.model.rules.Actor;
import com.pessimisticit.scarcity.world.model.rules.AreaView;
import com.pessimisticit.scarcity.world.model.rules.Bleed;
import com.pessimisticit.scarcity.world.model.rules.Break;
import com.pessimisticit.scarcity.world.model.rules.CreateItem;
import com.pessimisticit.scarcity.world.model.rules.Die;
import com.pessimisticit.scarcity.world.model.rules.DiscoverSkill;
import com.pessimisticit.scarcity.world.model.rules.EffectCall;
import com.pessimisticit.scarcity.world.model.rules.FakeContext;
import com.pessimisticit.scarcity.world.model.rules.LogTag;
import com.pessimisticit.scarcity.world.model.rules.MessageType;
import com.pessimisticit.scarcity.world.model.rules.Noise;
import com.pessimisticit.scarcity.world.model.rules.ScriptedRandom;
import com.pessimisticit.scarcity.world.model.rules.Settle;
import com.pessimisticit.scarcity.world.model.rules.Stack;
import com.pessimisticit.scarcity.world.model.rules.TestArea;
import java.util.Map;
import java.util.TreeMap;
import org.junit.jupiter.api.Test;

/** {@code damage}, and the {@code line-attack} a {@code throw} sets off. */
class DamageTest {

    private static final Position FROM = new Position(8.0, 4.0);
    private static final LineAttack LINE_ATTACK = new LineAttack(
            Damage.INSTANCE, new Break(new Settle(CreateItem.INSTANCE, Stack.INSTANCE)), DiscoverSkill.INSTANCE,
            Noise.INSTANCE);
    private static final Throw THROW = new Throw(LINE_ATTACK);

    private static final String GOBLIN = "entity:00000000-0000-4000-8000-000000000020";

    private static FakeContext ctx(Map<String, Entity> entities, ScriptedRandom rng) {
        return new FakeContext(TestArea.ROOM, entities, rng);
    }

    private static Entity goblin() {
        return Prototypes.get("goblin").withPosition(new Position(5.0, 4.0));
    }

    /** The seed's area with {@code id} played by {@code controller}. */
    private static AreaView controlled(String id, Controller controller) {
        Map<String, Entity> entities = new TreeMap<>(TestArea.seed());
        entities.put(id, entities.get(id).withController(controller));
        return TestArea.view(entities);
    }

    @Test
    void aBlowFindsTheHpRegainedSinceTheLastAndHoldsBackTheRest() {
        Creature struck = ((Creature) goblin().withHp(20.0).withMaxHp(20.0)).withBloodColor(null).struck(10.0, -50.0);
        FakeContext ctx = ctx(Map.of(GOBLIN, struck), new ScriptedRandom().normal(0.0));
        double regained = struck.asOf(ctx.time()).hp();
        assertThat(regained).isGreaterThan(10.0).isLessThan(20.0);
        Damage.INSTANCE.run(new Damage.Params(GOBLIN, FROM, 2.0, 0.5, 0.5, 4.0, DamageTypes.BLUDGEONING), ctx);
        Damage.Result result = (Damage.Result) ctx.result;
        assertThat(result.hpBefore()).isEqualTo(regained);
        Creature after = (Creature) ctx.entities.get(GOBLIN);
        assertThat(after.hp()).isEqualTo(regained - result.taken());
        assertThat(after.healing()).isEqualTo(Healing.struck(ctx.time(), Progression.REGENERATION_WHEN_STRUCK));
    }

    @Test
    void damageDrawsTruncatedAndLowersHp() {
        // gaussian 1.0 -> 2.0 + 0.5 * 1.0 = 2.5
        FakeContext ctx = ctx(TestArea.seed(), new ScriptedRandom().normal(1.0));
        Damage.INSTANCE.run(new Damage.Params(PILLAR, FROM, 2.0, 0.5, 0.5, 4.0, DamageTypes.BLUDGEONING), ctx);
        assertThat(ctx.entities.get(PILLAR).hp()).isEqualTo(97.5);
        Damage.Result result = (Damage.Result) ctx.result;
        assertThat(result.hpBefore()).isEqualTo(100.0);
        assertThat(result.hpAfter()).isEqualTo(97.5);
        assertThat(result.taken()).isEqualTo(2.5);
        assertThat(result.types().get("bludgeoning")).isEqualTo(new Damage.Part(2.5, 0.0, 1.0, 2.5));
        assertThat(result.types().get("slashing")).isEqualTo(new Damage.Part(0.0, 0.0, 1.0, 0.0));
        assertThat(WorldJson.toTree(ctx.draws.get(0).draw())).isEqualTo(TestArea.tree("""
                {"dist":"gaussian","mean":2.0,"sd":0.5,"truncate":{"min":0.5,"max":4.0},"value":2.5}"""));
    }

    @Test
    void damageNeverTakesHpBelowZero() {
        FakeContext ctx = ctx(Map.of(PILLAR, TestArea.pillar().withHp(1.0)), new ScriptedRandom().normal(3.0));
        Damage.INSTANCE.run(new Damage.Params(PILLAR, FROM, 2.0, 0.5, 0.5, 4.0, DamageTypes.BLUDGEONING), ctx);
        Damage.Result result = (Damage.Result) ctx.result;
        assertThat(result.hpAfter()).isEqualTo(0.0);
        assertThat(result.taken()).isEqualTo(2.0 + 0.5 * 3.0);
    }

    @Test
    void damageThatLeavesHpAt0KillsTheTarget() {
        FakeContext ctx = ctx(Map.of(PILLAR, TestArea.pillar().withHp(1.0)), new ScriptedRandom().normal(3.0));
        Damage.INSTANCE.run(new Damage.Params(PILLAR, FROM, 2.0, 0.5, 0.5, 4.0, DamageTypes.BLUDGEONING), ctx);
        assertThat(ctx.entities.get(PILLAR).hp()).isEqualTo(0.0);
        assertThat(ctx.triggered).extracting(EffectCall::type).containsExactly("die");
        assertThat(ctx.triggered.get(0).params()).isEqualTo(new Die.Params(PILLAR));
    }

    @Test
    void damageThatLeavesSomeHpDestroysNothing() {
        // gaussian -1.0 -> 2.0 - 0.5 = 1.5, from 1.6
        FakeContext ctx = ctx(Map.of(PILLAR, TestArea.pillar().withHp(1.6)), new ScriptedRandom().normal(-1.0));
        Damage.INSTANCE.run(new Damage.Params(PILLAR, FROM, 2.0, 0.5, 0.5, 4.0, DamageTypes.BLUDGEONING), ctx);
        assertThat(ctx.entities.get(PILLAR).hp()).isCloseTo(0.1, within(1e-12));
        assertThat(ctx.triggered).isEmpty();
    }

    @Test
    void armourDividesOnlyTheTypedPartOfTheBlow() {
        // z 0 -> 8.0, split 0.5 slashing / 0.5 bludgeoning; 10 slashing armour: divisor 1 + ln(1 + 10 / ARMOUR_K)
        double divisor = 1.0 + Math.log1p(10.0 / Damage.ARMOUR_K);
        Entity armoured = ((Creature) goblin().withHp(20.0)).withNaturalProtection(new Protection(10.0, 0.0, 0.0));
        FakeContext ctx = ctx(Map.of(GOBLIN, armoured), new ScriptedRandom().normal(0.0));
        DamageTypes half = new DamageTypes(0.5, 0.0, 0.5);
        Damage.INSTANCE.run(new Damage.Params(GOBLIN, FROM, 8.0, 0.5, 0.0, 100.0, half), ctx);
        Damage.Result result = (Damage.Result) ctx.result;
        assertThat(result.types().get("slashing").divisor()).isCloseTo(divisor, within(1e-9));
        assertThat(result.types().get("slashing").taken()).isCloseTo(4.0 / divisor, within(1e-9));
        assertThat(result.types().get("bludgeoning").taken()).isEqualTo(4.0);
        assertThat(result.taken()).isCloseTo(4.0 + 4.0 / divisor, within(1e-9));
        assertThat(ctx.entities.get(GOBLIN).hp()).isCloseTo(20.0 - 4.0 - 4.0 / divisor, within(1e-9));
        assertThat(ctx.draws).hasSize(1);
    }

    @Test
    void naturalAndWornArmourAddAndNeverStopTheDamage() {
        Entity armoured = ((Creature) goblin().withHp(20.0)).withNaturalProtection(new Protection(0.0, 400.0, 0.0))
                .withWornProtection(new Protection(0.0, 600.0, 0.0));
        FakeContext ctx = ctx(Map.of(GOBLIN, armoured), new ScriptedRandom().normal(0.0));
        Damage.INSTANCE.run(new Damage.Params(GOBLIN, FROM, 8.0, 0.5, 0.0, 100.0, DamageTypes.PIERCING), ctx);
        Damage.Part piercing = ((Damage.Result) ctx.result).types().get("piercing");
        assertThat(piercing.armour()).isEqualTo(1000.0);
        assertThat(piercing.taken()).isBetween(0.0, 8.0 / 4.0);
        assertThat(ctx.entities.get(GOBLIN).hp()).isLessThan(20.0);
    }

    @Test
    void damageSkipsATargetWithoutHpOrAGoneOneWithoutADraw() {
        FakeContext ctx = ctx(TestArea.seed(), new ScriptedRandom());
        Damage.INSTANCE.run(new Damage.Params(ORBITER, FROM, 2.0, 0.5, 0.5, 4.0, DamageTypes.BLUDGEONING), ctx);
        assertThat(ctx.result).isEqualTo(new Damage.Skipped("no hp"));
        Damage.INSTANCE.run(new Damage.Params("entity:gone", FROM, 2.0, 0.5, 0.5, 4.0, DamageTypes.BLUDGEONING), ctx);
        assertThat(ctx.result).isEqualTo(new Damage.Skipped("no hp"));
        assertThat(ctx.draws).isEmpty();
    }

    @Test
    void damageToACreatureWithBloodTriggersBleedWithTheFractionLostBeforeDie() {
        // goblin hp 8; damage mean 8, sd 0.5, z 0 -> 8: all of it
        FakeContext ctx = ctx(Map.of(GOBLIN, goblin()), new ScriptedRandom().normal(0.0));
        Position from = new Position(4.0, 4.0);
        Damage.INSTANCE.run(new Damage.Params(GOBLIN, from, 8.0, 0.5, 0.0, 100.0, DamageTypes.BLUDGEONING), ctx);
        assertThat(ctx.triggered).extracting(EffectCall::type).containsExactly("bleed", "die");
        assertThat(ctx.triggered.get(0).params()).isEqualTo(new Bleed.Params(GOBLIN, from, 1.0));
    }

    @Test
    void aCreatureHurtForTheFirstTimeDiscoversToughnessAndOneWithNoBloodDoesNotBleed() {
        Entity ooze = ((Creature) goblin()).withBloodColor(null);
        FakeContext ctx = ctx(Map.of(GOBLIN, ooze), new ScriptedRandom().normal(0.0));
        Damage.INSTANCE.run(new Damage.Params(GOBLIN, new Position(4.0, 4.0), 2.0, 0.5, 0.0, 100.0, DamageTypes.BLUDGEONING), ctx);
        assertThat(ctx.triggered).extracting(EffectCall::type).containsExactly("discover-skill");
        assertThat(ctx.triggered.getFirst().params())
                .isEqualTo(new DiscoverSkill.Params(GOBLIN, Progression.TOUGHNESS));
    }

    @Test
    void aCreatureThatHasFoundToughnessDoesNotDiscoverItAgain() {
        Entity tough = ((Creature) goblin()).withBloodColor(null).withSkills(Map.of(Progression.TOUGHNESS, 0.0));
        FakeContext ctx = ctx(Map.of(GOBLIN, tough), new ScriptedRandom().normal(0.0));
        Damage.INSTANCE.run(new Damage.Params(GOBLIN, new Position(4.0, 4.0), 2.0, 0.5, 0.0, 100.0, DamageTypes.BLUDGEONING), ctx);
        assertThat(ctx.triggered).isEmpty();
    }

    @Test
    void damageIsLevel5BetweenMobsAnd7WhenAUsersEntityIsHitOrHits() {
        Damage.Params hitPillar = new Damage.Params(PILLAR, FROM, 2.0, 0.5, 0.5, 4.0, DamageTypes.BLUDGEONING);
        assertThat(Damage.INSTANCE.logTag(hitPillar, controlled(ORBITER, new Controller.Service("orbital")), ORBITER))
                .isEqualTo(new LogTag(MessageType.DAMAGE, 5));
        assertThat(Damage.INSTANCE.logTag(hitPillar, controlled(PILLAR, new Controller.User("user-1")), ORBITER))
                .isEqualTo(new LogTag(MessageType.DAMAGE, 7));
        assertThat(Damage.INSTANCE.logTag(hitPillar, controlled(ORBITER, new Controller.User("user-1")), ORBITER))
                .isEqualTo(new LogTag(MessageType.DAMAGE, 7));
    }

    @Test
    void aThrowStartsALineAttackFromItsPositionAtThePoint() {
        Throw.Params throwAtPillar = new Throw.Params(new Position(5.0, 4.0), 0.2, 2.0, Projectiles.pebble());
        Actor self = TestArea.actor(ORBITER, TestArea.orbiter(), Map.of(PILLAR, TestArea.pillar()));
        assertThat(THROW.duration(throwAtPillar, self.entity())).isEqualTo(2.0);
        assertThat(THROW.onStart(throwAtPillar, self)).containsExactly(LINE_ATTACK.call(
                new LineAttack.Params(ORBITER, new Position(8.0, 4.0), new Position(5.0, 4.0), 0.2, Projectiles.pebble())));
        assertThat(THROW.apply(throwAtPillar, self).entity()).isEqualTo(self.entity());
    }
}
