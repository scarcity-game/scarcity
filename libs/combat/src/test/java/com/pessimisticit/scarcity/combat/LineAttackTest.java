package com.pessimisticit.scarcity.combat;

import static com.pessimisticit.scarcity.world.model.rules.TestArea.ORBITER;
import static com.pessimisticit.scarcity.world.model.rules.TestArea.PILLAR;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;

import com.pessimisticit.scarcity.world.model.Attributes;
import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.ItemPrototypes;
import com.pessimisticit.scarcity.world.model.ItemTemplate;
import com.pessimisticit.scarcity.world.model.Position;
import com.pessimisticit.scarcity.world.model.WorldJson;
import com.pessimisticit.scarcity.world.model.rules.Break;
import com.pessimisticit.scarcity.world.model.rules.CreateItem;
import com.pessimisticit.scarcity.world.model.rules.DiscoverSkill;
import com.pessimisticit.scarcity.world.model.rules.EffectCall;
import com.pessimisticit.scarcity.world.model.rules.FakeContext;
import com.pessimisticit.scarcity.world.model.rules.Noise;
import com.pessimisticit.scarcity.world.model.rules.ScriptedRandom;
import com.pessimisticit.scarcity.world.model.rules.Settle;
import com.pessimisticit.scarcity.world.model.rules.Stack;
import com.pessimisticit.scarcity.world.model.rules.TestArea;
import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** {@code line-attack}: the number checks of the old PebbleThrowTest, adapted to {@code at}. */
class LineAttackTest {

    private static final LineAttack LINE_ATTACK = new LineAttack(
            Damage.INSTANCE, new Break(new Settle(CreateItem.INSTANCE, Stack.INSTANCE)), DiscoverSkill.INSTANCE,
            Noise.INSTANCE);
    private static final Position FROM = new Position(8.0, 4.0);
    private static final Position PILLAR_CENTRE = new Position(5.0, 4.0);

    private static FakeContext attack(Map<String, Entity> entities, Position at, double scatter) {
        FakeContext ctx = new FakeContext(TestArea.ROOM, TestArea.enclosed(entities), new ScriptedRandom().normal(scatter, 0.0, 0.0));
        LINE_ATTACK.run(new LineAttack.Params(ORBITER, FROM, at, 0.2, Projectiles.pebble()), ctx);
        return ctx;
    }

    private static LineAttack.Result result(FakeContext ctx) {
        return (LineAttack.Result) ctx.result;
    }

    /** The room's west wall, from x -0.5 to 0. */
    private static final String WEST = "entity:00000000-0000-4000-8000-0000000000c4";

    private static Entity post(double x, double y) {
        return TestArea.state("""
                {"resourceKind":"entity","entityKind":"fixed","prototype":"post","name":"post","position":{"x":%s,"y":%s},"radius":0.5}""".formatted(x, y));
    }

    @Test
    void aStraightThrowHitsThePillarsNearSide() {
        FakeContext ctx = attack(TestArea.seed(), PILLAR_CENTRE, 0.0);
        assertThat(result(ctx).hit()).isEqualTo(PILLAR);
        assertThat(result(ctx).direction()).isCloseTo(Math.PI, within(1e-9));
        assertThat(result(ctx).point().x()).isCloseTo(5.5, within(1e-9));
        assertThat(result(ctx).point().y()).isCloseTo(4.0, within(1e-9));
        assertThat(ctx.draws).as("the scatter isn't logged").isEmpty();
    }

    @Test
    void theProjectileLandsWithAVariedMass() {
        double base = Projectiles.pebble().state().at(FROM).mass();
        FakeContext ctx = new FakeContext(TestArea.ROOM, TestArea.enclosed(TestArea.seed()),
                new ScriptedRandom().normal(0.0, -2.0));
        LINE_ATTACK.run(new LineAttack.Params(ORBITER, FROM, PILLAR_CENTRE, 0.2, Projectiles.pebble()), ctx);
        assertThat(ctx.draws).as("the mass isn't logged").isEmpty();
        assertThat(landing(ctx).mass()).isCloseTo(base - 2.0 * 0.05 * base, within(1e-12));
    }

    @Test
    void aScatteredThrowMissesAndMeetsTheWall() {
        // 1.5 * sd 0.2 = 0.3 rad off: the line passes 0.89 from the pillar's centre (radius 0.5)
        FakeContext ctx = attack(TestArea.seed(), PILLAR_CENTRE, 1.5);
        assertThat(result(ctx).hit()).isEqualTo(WEST);
        assertThat(result(ctx).direction()).isCloseTo(Math.PI + 0.3, within(1e-9));
        assertThat(result(ctx).point().x()).isCloseTo(0.0, within(1e-9));
        assertThat(result(ctx).point().y()).isCloseTo(4.0 - 8.0 * Math.tan(0.3), within(1e-9));
    }

    @Test
    void aWallInTheWayIsHitOnItsNearFace() {
        Map<String, Entity> entities = new HashMap<>(TestArea.seed());
        entities.put(TestArea.WALL, TestArea.wall(6.5, 3.0, 7.0, 5.0));
        FakeContext ctx = attack(entities, PILLAR_CENTRE, 0.0);
        assertThat(result(ctx).hit()).isEqualTo(TestArea.WALL);
        assertThat(result(ctx).point().x()).isCloseTo(7.0, within(1e-9));
        assertThat(result(ctx).point().y()).isCloseTo(4.0, within(1e-9));
    }

    @Test
    void theNearestEntryWinsWhereverTheAimIs() {
        Map<String, Entity> entities = new HashMap<>(TestArea.seed());
        entities.put("entity:00000000-0000-4000-8000-000000000009", post(2.0, 4.0));
        FakeContext ctx = attack(entities, new Position(2.0, 4.0), 0.0);
        assertThat(result(ctx).hit()).isEqualTo(PILLAR);
    }

    @Test
    void aTieGoesToTheLowerId() {
        // both circles meet the line y = 4 first at x = 5.4
        Map<String, Entity> entities = new HashMap<>();
        entities.put("entity:b", post(5.0, 4.3));
        entities.put("entity:a", post(5.0, 3.7));
        FakeContext ctx = attack(entities, PILLAR_CENTRE, 0.0);
        assertThat(result(ctx).hit()).isEqualTo("entity:a");
        assertThat(result(ctx).point().x()).isCloseTo(5.4, within(1e-9));
    }

    @Test
    void theSourceIsNeverHit() {
        Map<String, Entity> entities = new HashMap<>(TestArea.seed());
        entities.put(ORBITER, post(8.0, 4.0));
        FakeContext ctx = attack(entities, PILLAR_CENTRE, 0.0);
        assertThat(result(ctx).hit()).isEqualTo(PILLAR);
    }

    @Test
    void aThrownItemsDamageGrowsWithTheThrowersStrengthAndTheSquareRootOfItsMass() {
        Map<String, Entity> entities = new HashMap<>(TestArea.seed());
        entities.put(ORBITER, TestArea.orbiter().withAttributes(new Attributes(1.0, 3.0, 1.0, 1.0)));
        FakeContext ctx = attack(entities, PILLAR_CENTRE, 0.0);
        Damage.Params thrown = damage(ctx);
        double expected = LineAttack.THROWN_DAMAGE * Math.sqrt(0.03) * (1 + Math.log1p(3.0 / MeleeAttack.STRENGTH_K));
        assertThat(thrown.mean()).isCloseTo(expected, within(1e-12));
        assertThat(thrown.mean()).as("a pebble from strength 3 does about 1 to 2").isBetween(1.0, 2.0);
        assertThat(thrown.sd()).isCloseTo(MeleeAttack.DAMAGE_SD * expected, within(1e-12));
    }

    @Test
    void aThrownItemWithAWeaponDoesItsDamageTypes() {
        Projectile dagger = WorldJson.fromJson(TestArea.tree("""
                {"state":{"prototype":"pebble"},"speed":6.0,"p":0.5,
                 "item":{"prototype":"dagger"},"debris":{"prototype":"rubble"}}"""), Projectile.class);
        FakeContext ctx = new FakeContext(TestArea.ROOM, TestArea.enclosed(TestArea.seed()),
                new ScriptedRandom().normal(0.0, 0.0, 0.0));
        LINE_ATTACK.run(new LineAttack.Params(ORBITER, FROM, PILLAR_CENTRE, 0.2, dagger), ctx);
        assertThat(damage(ctx).damageTypes())
                .isEqualTo(ItemPrototypes.get("dagger").thrown().damageTypes());
    }

    private static Damage.Params damage(FakeContext ctx) {
        return (Damage.Params) ctx.triggered.stream().filter(call -> call.type().equals("damage")).findFirst()
                .orElseThrow().params();
    }

    private static Break.Params landing(FakeContext ctx) {
        return (Break.Params) ctx.triggered.stream().filter(call -> call.type().equals("break")).findFirst()
                .orElseThrow().params();
    }

    @Test
    void theProjectileHitsAtOnceThenLandsWhereTheLineStopped() {
        FakeContext ctx = attack(TestArea.seed(), PILLAR_CENTRE, 0.0);
        assertThat(ctx.triggered).extracting(EffectCall::type).containsExactly("discover-skill", "damage", "break", "noise");
        // a 30 g pebble from a thrower with no attributes: THROWN_DAMAGE x sqrt(0.03 kg) x 1
        assertThat(damage(ctx)).isEqualTo(Damage.Params.of(PILLAR, FROM,
                DamageRoll.around(LineAttack.THROWN_DAMAGE * Math.sqrt(0.03)), DamageTypes.BLUDGEONING));
        Break.Params landed = landing(ctx);
        assertThat(landed.at()).isEqualTo(result(ctx).point());
        assertThat(landed.p()).isEqualTo(Projectiles.pebble().p());
        assertThat(landed.item()).isEqualTo(new ItemTemplate("pebble"));
        assertThat(landed.debris()).isEqualTo(new ItemTemplate("rubble"));
        assertThat(ctx.created).isEmpty();
        assertThat(ctx.started).isEmpty();
    }

    @Test
    void aMissHitsTheWallAndLandsAtIt() {
        FakeContext ctx = attack(TestArea.seed(), PILLAR_CENTRE, 1.5);
        assertThat(damage(ctx).target()).isEqualTo(WEST);
        assertThat(landing(ctx).at()).isEqualTo(result(ctx).point());
    }

    @Test
    void aLineInAnAreaWithNoWallsFailsTheAdvance() {
        FakeContext ctx = new FakeContext(TestArea.ROOM, TestArea.seed(), new ScriptedRandom().normal(1.5));
        LineAttack.Params params = new LineAttack.Params(ORBITER, FROM, PILLAR_CENTRE, 0.2, Projectiles.pebble());
        assertThatThrownBy(() -> LINE_ATTACK.run(params, ctx)).isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("isn't enclosed by walls");
    }

    @Test
    void aThrowFromAgainstTheWallIntoItHitsItAndLandsAtTheThrower() {
        FakeContext ctx = new FakeContext(TestArea.ROOM, TestArea.walls(), new ScriptedRandom().normal(0.0, 0.0));
        Position from = new Position(0.0, 4.0);
        LineAttack.Params params = new LineAttack.Params(ORBITER, from, new Position(-1.0, 4.0), 0.0,
                Projectiles.pebble());
        LINE_ATTACK.run(params, ctx);
        assertThat(result(ctx)).isEqualTo(new LineAttack.Result(Math.PI, 0.0, 1.0, WEST, from));
        assertThat(ctx.triggered).extracting(EffectCall::type).containsExactly("damage", "break", "noise");
        assertThat(((Damage.Params) ctx.triggered.get(0).params()).target()).isEqualTo(WEST);
        assertThat(landing(ctx).at()).isEqualTo(from);
    }

    @Test
    void aThrowIsHeardWhereItLandsAndAPebbleIsQuieterThanABlow() {
        FakeContext ctx = attack(TestArea.seed(), PILLAR_CENTRE, 0.0);
        Noise.Params noise = (Noise.Params) ctx.triggered.getLast().params();
        assertThat(noise.from()).isEqualTo(result(ctx).point());
        assertThat(noise.by()).isEqualTo(ORBITER);
        assertThat(noise.loudness()).isCloseTo(Din.BLUDGEONING * Math.sqrt(0.03), within(1e-9));
    }

    @Test
    void aThrowIntoAnEntityItTouchesHitsItAndLandsAtTheThrower() {
        Position touching = new Position(8.0, 4.0 + 0.5);
        FakeContext ctx = new FakeContext(TestArea.ROOM, Map.of("entity:post", post(8.0, 4.5)),
                new ScriptedRandom().normal(0.0, 0.0));
        LineAttack.Params params = new LineAttack.Params(ORBITER, FROM, touching, 0.0, Projectiles.pebble());
        LINE_ATTACK.run(params, ctx);
        assertThat(result(ctx).hit()).isEqualTo("entity:post");
        assertThat(result(ctx).point()).isEqualTo(FROM);
        assertThat(ctx.triggered).extracting(EffectCall::type).containsExactly("damage", "break", "noise");
        assertThat(((Damage.Params) ctx.triggered.get(0).params()).target()).isEqualTo("entity:post");
        assertThat(landing(ctx).at()).isEqualTo(FROM);
    }

    @Test
    void aThrowDiscoversThrowingOnceAndNeverResetsIt() {
        FakeContext first = attack(TestArea.seed(), PILLAR_CENTRE, 0.0);
        assertThat(first.triggered.getFirst().params()).isEqualTo(new DiscoverSkill.Params(ORBITER, "throwing"));
        Map<String, Entity> entities = new HashMap<>(TestArea.seed());
        entities.put(ORBITER, TestArea.orbiter().withSkills(Map.of("throwing", 3.0)));
        FakeContext again = attack(entities, PILLAR_CENTRE, 0.0);
        assertThat(again.triggered).extracting(EffectCall::type).containsExactly("damage", "break", "noise");
    }

    @Test
    void theThrowingSkillRaisesTheDamageAndShrinksTheScatter() {
        Map<String, Entity> entities = new HashMap<>(TestArea.seed());
        entities.put(ORBITER, TestArea.orbiter().withAttributes(new Attributes(1.0, 3.0, 1.0, 1.0))
                .withSkills(Map.of("throwing", 10.0)));
        FakeContext ctx = attack(entities, PILLAR_CENTRE, 0.0);
        double factor = 1 + Math.log1p(10.0 / MeleeAttack.SKILL_K);
        assertThat(result(ctx).throwing()).isCloseTo(factor, within(1e-12));
        assertThat(result(ctx).scatter()).isCloseTo(0.2 / factor, within(1e-12));
        double unskilled = LineAttack.THROWN_DAMAGE * Math.sqrt(0.03) * (1 + Math.log1p(3.0 / MeleeAttack.STRENGTH_K));
        assertThat(damage(ctx).mean()).isCloseTo(unskilled * factor, within(1e-12));
    }
}
