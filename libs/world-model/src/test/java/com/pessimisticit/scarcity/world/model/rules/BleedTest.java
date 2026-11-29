package com.pessimisticit.scarcity.world.model.rules;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import com.pessimisticit.scarcity.world.model.BloodColor;
import com.pessimisticit.scarcity.world.model.Creature;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Position;
import com.pessimisticit.scarcity.world.model.Prototypes;
import com.pessimisticit.scarcity.world.model.Stain;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** bleed, and damage triggering it (docs/action-types.md, "Blood"). */
class BleedTest {

    private static final String GOBLIN = "entity:00000000-0000-4000-8000-000000000020";
    private static final String EAST_WALL = "entity:00000000-0000-4000-8000-0000000000c2";
    private static final String BLOOD = "entity:created-1";

    private static Entity goblin(double x) {
        return Prototypes.get("goblin").withPosition(new Position(x, 4.0));
    }

    private static FakeContext ctx(Entity target, ScriptedRandom rng) {
        return new FakeContext(TestArea.ROOM, TestArea.enclosed(Map.of(GOBLIN, target)), rng);
    }

    private static Bleed.Params hit(double from, double fraction) {
        return new Bleed.Params(GOBLIN, new Position(from, 4.0), fraction);
    }

    @Test
    void aSmallWoundUnderTheThresholdLeavesNoBlood() {
        FakeContext ctx = ctx(goblin(5.0), new ScriptedRandom().normal(0.0));
        Bleed.INSTANCE.run(hit(4.0, 0.2), ctx);
        assertThat(ctx.result).isEqualTo(new Bleed.Clean(0.25));
        assertThat(ctx.created).isEmpty();
        assertThat(ctx.draws).extracting(FakeContext.Drawn::forWhat).containsExactly("threshold");
    }

    @Test
    void aWoundOverTheThresholdSpraysBloodAwayFromTheBlowOntoTheFloor() {
        // threshold 0.25, gap 0.2; straight on; distance mean 0.4; radius 0.25 * 0.5; wait 100 s
        FakeContext ctx = ctx(goblin(5.0), new ScriptedRandom().normal(0.0, 0.0, 0.0, 0.0, 0.0));
        Bleed.INSTANCE.run(hit(4.0, 0.45), ctx);
        Stain blood = (Stain) ctx.entities.get(BLOOD);
        assertThat(blood.prototype()).isEqualTo(Stain.BLOOD);
        assertThat(blood.bloodColor()).contains(BloodColor.RED);
        assertThat(blood.on()).isNull();
        assertThat(blood.direction()).hasValue(0.0);
        assertThat(blood.position().x()).isCloseTo(5.25 + 0.4, within(1e-9));
        assertThat(blood.position().y()).isCloseTo(4.0, within(1e-9));
        assertThat(blood.radius()).isCloseTo(0.25 * 0.5, within(1e-9));
        assertThat(ctx.draws).extracting(FakeContext.Drawn::forWhat)
                .containsExactly("threshold", "direction", "distance", "radius", "wait");
        assertThat(ctx.started).extracting(FakeContext.Started::id).containsExactly(BLOOD);
    }

    @Test
    void bloodThatReachesAWallIsOnTheWallWhereItHit() {
        // gap 0.75, distance mean 1.5 from the edge at 9.25: the east wall at 10 is nearer
        FakeContext ctx = ctx(goblin(9.0), new ScriptedRandom().normal(0.0, 0.0, 0.0, 0.0, 0.0));
        Bleed.INSTANCE.run(hit(8.0, 1.0), ctx);
        Stain blood = (Stain) ctx.entities.get(BLOOD);
        assertThat(blood.on()).isEqualTo(EAST_WALL);
        assertThat(blood.position().x()).isCloseTo(10.0, within(1e-9));
        assertThat(blood.radius()).isCloseTo(0.25 * 1.05, within(1e-9));
        Bleed.Splatter result = (Bleed.Splatter) ctx.result;
        assertThat(result.on()).isEqualTo(EAST_WALL);
        assertThat(result.gap()).isCloseTo(0.75, within(1e-9));
        assertThat(result.lasts()).isEqualTo(100.0);
    }

    @Test
    void aCreatureWithNoBloodDoesNotBleed() {
        Entity ooze = ((Creature) goblin(5.0)).withBloodColor(null);
        FakeContext ctx = ctx(ooze, new ScriptedRandom());
        Bleed.INSTANCE.run(hit(4.0, 1.0), ctx);
        assertThat(ctx.result).isEqualTo(new Bleed.Skipped("no blood"));
    }

    @Test
    void damageToACreatureWithBloodTriggersBleedWithTheFractionLostBeforeDie() {
        // goblin hp 8; damage mean 8, sd 0.5, z 0 -> 8: all of it
        FakeContext ctx = ctx(goblin(5.0), new ScriptedRandom().normal(0.0));
        Position from = new Position(4.0, 4.0);
        Damage.INSTANCE.run(new Damage.Params(GOBLIN, from, 8.0, 0.5, 0.0, 100.0), ctx);
        assertThat(ctx.triggered).extracting(EffectCall::type).containsExactly("bleed", "die");
        assertThat(ctx.triggered.get(0).params()).isEqualTo(new Bleed.Params(GOBLIN, from, 1.0));
    }

    @Test
    void damageToACreatureWithNoBloodDoesNotTriggerBleed() {
        Entity ooze = ((Creature) goblin(5.0)).withBloodColor(null);
        FakeContext ctx = ctx(ooze, new ScriptedRandom().normal(0.0));
        Damage.INSTANCE.run(new Damage.Params(GOBLIN, new Position(4.0, 4.0), 2.0, 0.5, 0.0, 100.0), ctx);
        assertThat(ctx.triggered).isEmpty();
    }
}
