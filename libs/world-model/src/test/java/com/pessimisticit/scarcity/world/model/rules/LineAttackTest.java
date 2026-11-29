package com.pessimisticit.scarcity.world.model.rules;

import static com.pessimisticit.scarcity.world.model.rules.TestArea.ORBITER;
import static com.pessimisticit.scarcity.world.model.rules.TestArea.PILLAR;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;

import com.pessimisticit.scarcity.world.model.Draw;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.ItemTemplate;
import com.pessimisticit.scarcity.world.model.Position;
import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** {@code line-attack}: the number checks of the old PebbleThrowTest, adapted to {@code at}. */
class LineAttackTest {

    private static final LineAttack LINE_ATTACK = new LineAttack(
            Damage.INSTANCE, new Break(new Settle(CreateItem.INSTANCE, Stack.INSTANCE)));
    private static final Position FROM = new Position(8.0, 4.0);
    private static final Position PILLAR_CENTRE = new Position(5.0, 4.0);

    private static FakeContext attack(Map<String, Entity> entities, Position at, double scatter) {
        FakeContext ctx = new FakeContext(TestArea.ROOM, TestArea.enclosed(entities), new ScriptedRandom().normal(scatter, 0.0, 0.0));
        LINE_ATTACK.run(new LineAttack.Params(ORBITER, FROM, at, 0.2, TestArea.projectile()), ctx);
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
        assertThat(ctx.draws).first().isEqualTo(new FakeContext.Drawn("scatter", new Draw.Gaussian(0.0, 0.2, null, 0.0)));
    }

    @Test
    void theProjectilesMassIsARecordedDraw() {
        double base = TestArea.projectile().state().at(FROM).mass();
        FakeContext ctx = new FakeContext(TestArea.ROOM, TestArea.enclosed(TestArea.seed()),
                new ScriptedRandom().normal(0.0, -2.0));
        LINE_ATTACK.run(new LineAttack.Params(ORBITER, FROM, PILLAR_CENTRE, 0.2, TestArea.projectile()), ctx);
        assertThat(ctx.draws).extracting(FakeContext.Drawn::forWhat).containsExactly("scatter", "mass");
        Draw.Gaussian massDraw = (Draw.Gaussian) ctx.draws.get(1).draw();
        assertThat(massDraw.mean()).isEqualTo(base);
        assertThat(massDraw.sd()).isCloseTo(0.05 * base, within(1e-12));
        assertThat(massDraw.value()).isCloseTo(base - 2.0 * 0.05 * base, within(1e-12));
        assertThat(landing(ctx).mass()).isEqualTo(massDraw.value());
    }

    @Test
    void aScatteredThrowMissesAndMeetsTheWall() {
        // 1.5 * sd 0.2 = 0.3 rad off: the line passes 0.89 from the pillar's centre (radius 0.5)
        FakeContext ctx = attack(TestArea.seed(), PILLAR_CENTRE, 1.5);
        assertThat(result(ctx).hit()).isEqualTo(WEST);
        assertThat(result(ctx).direction()).isCloseTo(Math.PI + 0.3, within(1e-9));
        assertThat(result(ctx).point().x()).isCloseTo(0.0, within(1e-9));
        assertThat(result(ctx).point().y()).isCloseTo(4.0 - 8.0 * Math.tan(0.3), within(1e-9));
        Draw.Gaussian scatter = (Draw.Gaussian) ctx.draws.get(0).draw();
        assertThat(scatter.sd()).isEqualTo(0.2);
        assertThat(scatter.value()).isCloseTo(0.3, within(1e-12));
    }

    @Test
    void aWallInTheWayIsHitOnItsNearFace() {
        Map<String, Entity> entities = new java.util.HashMap<>(TestArea.seed());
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

    private static Break.Params landing(FakeContext ctx) {
        return (Break.Params) ctx.triggered.get(ctx.triggered.size() - 1).params();
    }

    @Test
    void theProjectileHitsAtOnceThenLandsWhereTheLineStopped() {
        FakeContext ctx = attack(TestArea.seed(), PILLAR_CENTRE, 0.0);
        assertThat(ctx.triggered).extracting(EffectCall::type).containsExactly("damage", "break");
        assertThat(ctx.triggered.get(0).params()).isEqualTo(Damage.Params.of(PILLAR, FROM, new DamageRoll(2.0, 0.5, 0.5, 4.0)));
        Break.Params landed = landing(ctx);
        assertThat(landed.at()).isEqualTo(result(ctx).point());
        assertThat(landed.p()).isEqualTo(TestArea.projectile().p());
        assertThat(landed.item()).isEqualTo(new ItemTemplate("pebble"));
        assertThat(landed.debris()).isEqualTo(new ItemTemplate("rubble"));
        assertThat(ctx.created).isEmpty();
        assertThat(ctx.started).isEmpty();
    }

    @Test
    void aMissHitsTheWallAndLandsAtIt() {
        FakeContext ctx = attack(TestArea.seed(), PILLAR_CENTRE, 1.5);
        assertThat(((Damage.Params) ctx.triggered.get(0).params()).target()).isEqualTo(WEST);
        assertThat(landing(ctx).at()).isEqualTo(result(ctx).point());
    }

    @Test
    void aLineInAnAreaWithNoWallsFailsTheAdvance() {
        FakeContext ctx = new FakeContext(TestArea.ROOM, TestArea.seed(), new ScriptedRandom().normal(1.5));
        LineAttack.Params p = new LineAttack.Params(ORBITER, FROM, PILLAR_CENTRE, 0.2, TestArea.projectile());
        assertThatThrownBy(() -> LINE_ATTACK.run(p, ctx)).isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("isn't enclosed by walls");
    }

    @Test
    void aThrowFromAgainstTheWallIntoItHitsItAndLandsAtTheThrower() {
        FakeContext ctx = new FakeContext(TestArea.ROOM, TestArea.walls(), new ScriptedRandom().normal(0.0, 0.0));
        Position from = new Position(0.0, 4.0);
        LineAttack.Params p = new LineAttack.Params(ORBITER, from, new Position(-1.0, 4.0), 0.0,
                TestArea.projectile());
        LINE_ATTACK.run(p, ctx);
        assertThat(result(ctx)).isEqualTo(new LineAttack.Result(Math.PI, WEST, from));
        assertThat(ctx.triggered).extracting(EffectCall::type).containsExactly("damage", "break");
        assertThat(((Damage.Params) ctx.triggered.get(0).params()).target()).isEqualTo(WEST);
        assertThat(landing(ctx).at()).isEqualTo(from);
    }

    @Test
    void aThrowIntoAnEntityItTouchesHitsItAndLandsAtTheThrower() {
        Position touching = new Position(8.0, 4.0 + 0.5);
        FakeContext ctx = new FakeContext(TestArea.ROOM, Map.of("entity:post", post(8.0, 4.5)),
                new ScriptedRandom().normal(0.0, 0.0));
        LineAttack.Params p = new LineAttack.Params(ORBITER, FROM, touching, 0.0, TestArea.projectile());
        LINE_ATTACK.run(p, ctx);
        assertThat(result(ctx).hit()).isEqualTo("entity:post");
        assertThat(result(ctx).point()).isEqualTo(FROM);
        assertThat(ctx.triggered).extracting(EffectCall::type).containsExactly("damage", "break");
        assertThat(((Damage.Params) ctx.triggered.get(0).params()).target()).isEqualTo("entity:post");
        assertThat(landing(ctx).at()).isEqualTo(FROM);
    }
}
