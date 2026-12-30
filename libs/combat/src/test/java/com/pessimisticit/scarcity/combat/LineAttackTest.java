package com.pessimisticit.scarcity.combat;

import static com.pessimisticit.scarcity.world.model.rules.TestArea.HERMIT;
import static com.pessimisticit.scarcity.world.model.rules.TestArea.PILLAR;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import com.pessimisticit.scarcity.world.model.Attributes;
import com.pessimisticit.scarcity.world.model.Draw;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Item;
import com.pessimisticit.scarcity.world.model.ItemPrototypes;
import com.pessimisticit.scarcity.world.model.ItemTemplate;
import com.pessimisticit.scarcity.world.model.Position;
import com.pessimisticit.scarcity.world.model.Prototypes;
import com.pessimisticit.scarcity.world.model.Quality;
import com.pessimisticit.scarcity.world.model.item.Equippable;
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
import java.util.Map;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

/** {@code line-attack}: what is thrown leaves the thrower, hits as a blow does or misses, and lands. */
class LineAttackTest {

    private static final Settle SETTLE = new Settle(CreateItem.INSTANCE, Stack.INSTANCE);
    private static final LineAttack LINE_ATTACK =
            new LineAttack(Damage.INSTANCE, DiscoverSkill.INSTANCE, SETTLE, new Break(SETTLE), Noise.INSTANCE);
    private static final String GOBLIN = "entity:00000000-0000-4000-8000-000000000021";
    private static final String CARRIED = "item:created-1";

    private static Entity goblin() {
        return Prototypes.standard().get("goblin").withPosition(new Position(5.0, 4.0)).withSkills(Map.of());
    }

    private static Entity thrower() {
        return TestArea.hermit().withRadius(0.3).withAttributes(new Attributes(1.0, 3.0, 5.0, 1.0));
    }

    /** {@code thrower} has thrown {@code item} at {@code target}, the hit draw's z being {@code hit}. */
    private static FakeContext thrown(Entity thrower, Item item, Entity target, double hit) {
        FakeContext ctx = new FakeContext(TestArea.ROOM, Map.of(HERMIT, thrower, GOBLIN, target),
                new ScriptedRandom().normal(hit));
        ctx.createItem(HERMIT, item);
        LINE_ATTACK.run(new LineAttack.Params(HERMIT, GOBLIN, CARRIED), ctx);
        return ctx;
    }

    private static Item pebbles(double count) {
        Item pebble = ItemPrototypes.standard().get("pebble");
        return IntStream.range(1, (int) count).mapToObj(_ -> pebble).reduce(pebble, Item::combine);
    }

    private static LineAttack.Result result(FakeContext ctx) {
        return (LineAttack.Result) ctx.result;
    }

    private static <T extends Record> T params(FakeContext ctx, Class<T> type) {
        return ctx.triggered.stream().map(EffectCall::params).filter(type::isInstance).map(type::cast)
                .reduce((one, other) -> {
                    throw new AssertionError("two " + type);
                }).orElseThrow();
    }

    @Test
    void oneOfAStackIsThrownAndTheRestStays() {
        FakeContext ctx = thrown(thrower(), pebbles(3.0), goblin(), 9.0);
        assertThat(ctx.peekItem(CARRIED).count()).isEqualTo(2.0);
        assertThat(ctx.peekItem(CARRIED).mass()).isCloseTo(60.0, within(1e-9));
        Break.Params landed = params(ctx, Break.Params.class);
        assertThat(landed.item().count()).isEqualTo(1.0);
        assertThat(landed.item().mass()).isCloseTo(30.0, within(1e-9));
        assertThat(landed.item().id()).isNull();
        assertThat(landed.debris()).isEqualTo(new ItemTemplate("rubble"));
    }

    @Test
    void theLastPebbleAndAWieldedDaggerLeaveTheThrower() {
        assertThat(thrown(thrower(), pebbles(1.0), goblin(), 9.0).items()).isEmpty();
        Item fine = ((Equippable) ItemPrototypes.standard().get("dagger")).withQuality(Quality.FINE);
        FakeContext ctx = thrown(thrower(), fine.withEquipped(true), goblin(), 9.0);
        assertThat(ctx.items()).isEmpty();
        assertThat(result(ctx).thrown()).isEqualTo("fine dagger");
        assertThat(params(ctx, Settle.Params.class).item()).as("the same dagger, not one like it").isEqualTo(fine);
    }

    @Test
    void aHitDoesDamageByMassAttributesAndTheThrowingSkill() {
        Item dagger = ItemPrototypes.standard().get("dagger");
        FakeContext ctx = thrown(thrower().withSkills(Map.of("throwing", 9.0)), dagger, goblin(), 9.0);
        // Four fifths of a dagger's power is dexterity's: 3 x 0.2 + 5 x 0.8.
        double mean = LineAttack.THROWN_DAMAGE * Math.sqrt(0.45) * (1 + Math.log1p(4.6 / MeleeAttack.STRENGTH_K))
                * (1 + Math.log(2));
        Damage.Params damage = params(ctx, Damage.Params.class);
        assertThat(damage.target()).isEqualTo(GOBLIN);
        assertThat(result(ctx).crushing()).as("a draw that high is").isTrue();
        assertThat(damage.mode()).isCloseTo(MeleeAttack.CRUSHING_DAMAGE * mean, within(1e-9));
        assertThat(damage.damageTypes()).isEqualTo(dagger.thrown().damageTypes());
        assertThat(result(ctx).hit()).isEqualTo(GOBLIN);
        assertThat(ctx.draws).extracting(FakeContext.Drawn::forWhat).containsExactly("hit");
    }

    @Test
    void aMissHurtsNobodyAndLandsAtTheTargetsNearEdgeAsAHitDoes() {
        FakeContext miss = thrown(thrower(), ItemPrototypes.standard().get("dagger"), goblin(), -9.0);
        assertThat(result(miss).hit()).isNull();
        assertThat(miss.triggered).extracting(EffectCall::type)
                .containsExactly("discover-skill", "discover-skill", "settle", "noise");
        assertThat(miss.peek(GOBLIN).foes()).as("a miss angers it too").contains(HERMIT);
        Position point = params(miss, Settle.Params.class).at();
        assertThat(point.x()).isCloseTo(5.0 + goblin().radius(), within(1e-9));
        assertThat(point.y()).isCloseTo(4.0, within(1e-9));
        assertThat(result(thrown(thrower(), ItemPrototypes.standard().get("dagger"), goblin(), 9.0)).point())
                .isEqualTo(point);
    }

    @Test
    void aThrowIsHeardWhereItLandsAndAPebbleIsQuieterThanABlow() {
        FakeContext ctx = thrown(thrower(), pebbles(1.0), goblin(), -9.0);
        Noise.Params noise = params(ctx, Noise.Params.class);
        assertThat(noise.from()).isEqualTo(result(ctx).point());
        assertThat(noise.by()).isEqualTo(HERMIT);
        assertThat(noise.loudness()).isCloseTo(Din.BLUDGEONING * Math.sqrt(0.03), within(1e-9));
    }

    @Test
    void whatTouchesTheThrowerIsHitWhereItStands() {
        Entity close = goblin().withPosition(new Position(8.0, 4.1));
        assertThat(result(thrown(thrower(), pebbles(1.0), close, 9.0)).point()).isEqualTo(new Position(8.0, 4.0));
    }

    @Test
    void aThingWithNoHpIsHitWithNoDraw() {
        FakeContext ctx = new FakeContext(TestArea.ROOM,
                Map.of(HERMIT, TestArea.hermit(), PILLAR, TestArea.pillar().withDamageable(false)),
                new ScriptedRandom());
        ctx.createItem(HERMIT, pebbles(1.0));
        LINE_ATTACK.run(new LineAttack.Params(HERMIT, PILLAR, CARRIED), ctx);
        assertThat(result(ctx).hit()).isEqualTo(PILLAR);
        assertThat(ctx.triggered).extracting(EffectCall::type).containsExactly("break", "noise");
        assertThat(ctx.draws).isEmpty();
    }

    @Test
    void aThrowerWithoutAttributesThrowsAsIfTheyAddedNothing() {
        FakeContext ctx = thrown(TestArea.hermit(), pebbles(1.0), goblin(), 9.0);
        assertThat(result(ctx).force().mode())
                .isCloseTo(LineAttack.THROWN_DAMAGE * Math.sqrt(0.03), within(1e-12));
    }

    @Test
    void theOddsAreThoseOfTheDrawsTheThrowMakes() {
        FakeContext ctx = new FakeContext(TestArea.ROOM, Map.of(HERMIT, thrower(), GOBLIN, goblin()),
                new ScriptedRandom().uniform(0.9).normal(3.0, 0.0));
        ctx.createItem(HERMIT, pebbles(4.0));
        ThrowOdds odds = ThrowOdds.of(ctx, HERMIT, GOBLIN, CARRIED);
        assertThat(ctx.triggered).isEmpty();

        LINE_ATTACK.run(new LineAttack.Params(HERMIT, GOBLIN, CARRIED), ctx);
        Draw.Gaussian hit = (Draw.Gaussian) ctx.draws.getFirst().draw();
        assertThat(odds.hit().mean()).isEqualTo(hit.mean());
        assertThat(odds.hit().sd()).isEqualTo(hit.sd());
        Damage.INSTANCE.run(params(ctx, Damage.Params.class), ctx);
        assertThat(odds.damage().crushing().mode()).isCloseTo(((Damage.Result) ctx.result).taken(), within(1e-9));
        assertThat(odds.duration()).isEqualTo(Throw.THROW_TIME);
        assertThat(odds.distance()).isCloseTo(3.0 - 0.3 - goblin().radius(), within(1e-9));
        assertThat(odds.range()).isEqualTo(new Missile(thrower(), ItemPrototypes.standard().get("pebble")).range());
    }
}
