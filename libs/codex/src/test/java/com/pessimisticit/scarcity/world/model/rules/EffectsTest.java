package com.pessimisticit.scarcity.world.model.rules;

import static org.assertj.core.api.Assertions.assertThat;

import com.pessimisticit.scarcity.world.model.ActionSpec;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Item;
import com.pessimisticit.scarcity.world.model.ItemTemplate;
import com.pessimisticit.scarcity.world.model.Position;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** break, create, destroy, and the effect that decay sets off. */
class EffectsTest {

    private static final String PEBBLE = "entity:00000000-0000-4000-8000-000000000010";

    private static FakeContext ctx(Map<String, Entity> entities, ScriptedRandom rng) {
        return new FakeContext(TestArea.ROOM, entities, rng);
    }

    private static Entity pebble() {
        return TestArea.state("""
                {"resourceKind":"entity","entityKind":"mob","prototype":"pebble","name":"pebble",\
                "position":{"x":5.5,"y":4.0},"mass":31.5,"speed":6.0,"actions":["decay"]}""");
    }

    private static final Decay DECAY = new Decay(Destroy.INSTANCE);
    private static final Settle SETTLE = new Settle(CreateItem.INSTANCE, Stack.INSTANCE);
    private static final Break BREAK = new Break(SETTLE);

    private static Break.Params breakPebble(double probability) {
        return new Break.Params(new Position(5.5, 4.0), probability, new ItemTemplate("pebble").of(31.5),
                new ItemTemplate("rubble"));
    }

    @Test
    void aBreakSettlesRubbleOfItsMassWhereItLanded() {
        FakeContext ctx = ctx(Map.of(), new ScriptedRandom().uniform(0.1));
        BREAK.run(breakPebble(0.5), ctx);
        assertThat(ctx.draws).as("the break draw isn't logged").isEmpty();
        assertThat(ctx.triggered).extracting(EffectCall::type).containsExactly("settle");
        Settle.Params settle = (Settle.Params) ctx.triggered.get(0).params();
        assertThat(settle.at()).isEqualTo(new Position(5.5, 4.0));
        assertThat(settle.item().prototype()).isEqualTo("rubble");
        assertThat(settle.item().measure()).isEqualTo(Item.Measure.MASS);
        assertThat(settle.item().mass()).isEqualTo(31.5);
        assertThat(settle.item().count()).isNull();
        assertThat(ctx.started).isEmpty();
    }

    @Test
    void noBreakSettlesOnePebbleOfItsMass() {
        FakeContext ctx = ctx(Map.of(), new ScriptedRandom().uniform(0.9));
        BREAK.run(breakPebble(0.5), ctx);
        assertThat(ctx.triggered).extracting(EffectCall::type).containsExactly("settle");
        Item pebble = ((Settle.Params) ctx.triggered.get(0).params()).item();
        assertThat(pebble.prototype()).isEqualTo("pebble");
        assertThat(pebble.count()).isEqualTo(1.0);
        assertThat(pebble.mass()).isEqualTo(31.5);
        assertThat(ctx.started).isEmpty();
    }

    @Test
    void createMakesTheEntityAndStartsItsAction() {
        FakeContext ctx = ctx(Map.of(), new ScriptedRandom());
        ActionSpec decay = DECAY.spec(new Decay.Params(5.0));
        Create.INSTANCE.run(new Create.Params(FakeContext.AREA, pebble(), decay), ctx);
        assertThat(ctx.created).containsExactly("entity:created-1");
        assertThat(ctx.entities.get("entity:created-1")).isEqualTo(pebble());
        assertThat(ctx.started).containsExactly(new FakeContext.Started("entity:created-1", decay));

        Create.INSTANCE.run(new Create.Params(FakeContext.AREA, pebble(), null), ctx);
        assertThat(ctx.started).hasSize(1);
    }

    @Test
    void destroyDestroys() {
        FakeContext ctx = ctx(Map.of(PEBBLE, pebble()), new ScriptedRandom());
        Destroy.INSTANCE.run(new Destroy.Params(PEBBLE), ctx);
        assertThat(ctx.destroyed).containsExactly(PEBBLE);
        assertThat(ctx.exists(PEBBLE)).isFalse();
    }

    @Test
    void aDecayEndsByDestroyingItself() {
        Actor self = TestArea.actor(PEBBLE, pebble(), Map.of());
        assertThat(DECAY.onEnd(new Decay.Params(20.0), self))
                .containsExactly(Destroy.INSTANCE.call(new Destroy.Params(PEBBLE)));
    }
}
