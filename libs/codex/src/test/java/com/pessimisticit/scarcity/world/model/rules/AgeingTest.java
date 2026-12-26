package com.pessimisticit.scarcity.world.model.rules;

import static org.assertj.core.api.Assertions.assertThat;

import com.pessimisticit.scarcity.world.model.Ageable;
import com.pessimisticit.scarcity.world.model.BloodColor;
import com.pessimisticit.scarcity.world.model.Body;
import com.pessimisticit.scarcity.world.model.Corpse;
import com.pessimisticit.scarcity.world.model.Creature;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Position;
import com.pessimisticit.scarcity.world.model.Prototypes;
import com.pessimisticit.scarcity.world.model.Stain;
import com.pessimisticit.scarcity.world.model.WorldJson;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** die, age and next-stage: corpses and stains moving through their stages (docs/action-types.md, "Ageing"). */
class AgeingTest {

    private static final String GOBLIN = "entity:00000000-0000-4000-8000-000000000020";
    private static final String CORPSE = "entity:00000000-0000-4000-8000-000000000021";
    private static final Position AT = new Position(3.0, 2.0);

    private static Creature goblin() {
        return (Creature) Prototypes.standard().get("goblin").withPosition(AT);
    }

    private static FakeContext ctx(Map<String, Entity> entities, ScriptedRandom rng) {
        return new FakeContext(TestArea.ROOM, entities, rng);
    }

    private static Corpse corpse(String stage, boolean bones) {
        Creature dead = (Creature) goblin().withBody(new Body(bones));
        return (Corpse) Corpse.of(dead).atStage(stage);
    }

    @Test
    void aDeadCreatureLeavesAFreshCorpseThatStartsAgeing() {
        // gaussian 1.0 -> 200 + 20 = 220 s fresh
        FakeContext ctx = ctx(Map.of(GOBLIN, goblin()), new ScriptedRandom().normal(1.0));
        Die.INSTANCE.run(new Die.Params(GOBLIN), ctx);

        assertThat(ctx.destroyed).containsExactly(GOBLIN);
        assertThat(ctx.created).hasSize(1);
        Corpse corpse = (Corpse) ctx.entities.get(ctx.created.get(0));
        assertThat(corpse.prototype()).isEqualTo(Corpse.FRESH);
        assertThat(corpse.name()).isEqualTo("goblin corpse");
        assertThat(corpse.of()).isEqualTo("goblin");
        assertThat(corpse.bones()).isTrue();
        assertThat(corpse.position()).isEqualTo(AT);
        assertThat(corpse.radius()).isEqualTo(goblin().radius());
        assertThat(corpse.mass()).isEqualTo(goblin().mass());
        assertThat(corpse.overlap()).isTrue();
        assertThat(corpse.damageable()).isFalse();
        assertThat(ctx.started).hasSize(1);
        assertThat(ctx.started.get(0).id()).isEqualTo(ctx.created.get(0));
        assertThat(ctx.started.get(0).actionSpec().type()).isEqualTo("age");
        assertThat(ctx.started.get(0).actionSpec().params().get("duration").asDouble()).isEqualTo(220.0);
        assertThat(ctx.draws).as("the wait isn't logged").isEmpty();
        assertThat(ctx.result).isEqualTo(new Die.Result(ctx.created.get(0), 220.0));
    }

    @Test
    void somethingWithNoBodyIsDestroyedAndLeavesNothing() {
        FakeContext ctx = ctx(Map.of(TestArea.PILLAR, TestArea.pillar()), new ScriptedRandom());
        Die.INSTANCE.run(new Die.Params(TestArea.PILLAR), ctx);
        assertThat(ctx.destroyed).containsExactly(TestArea.PILLAR);
        assertThat(ctx.created).isEmpty();
        assertThat(ctx.started).isEmpty();
        assertThat(ctx.result).isEqualTo(new Die.Result(null, null));
    }

    @Test
    void aGoneTargetIsSkipped() {
        FakeContext ctx = ctx(Map.of(), new ScriptedRandom());
        Die.INSTANCE.run(new Die.Params(GOBLIN), ctx);
        assertThat(ctx.result).isEqualTo(new Die.Skipped("gone"));
    }

    @Test
    void aFreshCorpseRotsKeepingItsPlaceAndStartsItsNextWait() {
        // gaussian 0.0 -> 600 s, the mean
        FakeContext ctx = ctx(Map.of(CORPSE, corpse(Corpse.FRESH, true)), new ScriptedRandom().normal(0.0));
        NextStage.INSTANCE.run(new NextStage.Params(CORPSE), ctx);

        Corpse rotten = (Corpse) ctx.entities.get(CORPSE);
        assertThat(rotten.prototype()).isEqualTo(Corpse.ROTTEN);
        assertThat(rotten.name()).isEqualTo("rotten goblin corpse");
        assertThat(rotten.position()).isEqualTo(AT);
        assertThat(rotten.of()).isEqualTo("goblin");
        assertThat(ctx.started.get(0).actionSpec().params().get("duration").asDouble()).isEqualTo(600.0);
        assertThat(ctx.result).isEqualTo(new NextStage.Result(Corpse.FRESH, Corpse.ROTTEN, 600.0));
    }

    @Test
    void aRottenCorpseWithBonesEndsAsBonesForGood() {
        FakeContext ctx = ctx(Map.of(CORPSE, corpse(Corpse.ROTTEN, true)), new ScriptedRandom());
        NextStage.INSTANCE.run(new NextStage.Params(CORPSE), ctx);
        Entity bones = ctx.entities.get(CORPSE);
        assertThat(bones.prototype()).isEqualTo(Corpse.BONES);
        assertThat(bones.name()).isEqualTo("goblin bones");
        assertThat(ctx.started).isEmpty();
        assertThat(ctx.result).isEqualTo(new NextStage.Result(Corpse.ROTTEN, Corpse.BONES, null));
    }

    @Test
    void aRottenCorpseWithNoBonesIsGone() {
        FakeContext ctx = ctx(Map.of(CORPSE, corpse(Corpse.ROTTEN, false)), new ScriptedRandom());
        NextStage.INSTANCE.run(new NextStage.Params(CORPSE), ctx);
        assertThat(ctx.destroyed).containsExactly(CORPSE);
        assertThat(ctx.result).isEqualTo(new NextStage.Result(Corpse.ROTTEN, null, null));
    }

    @Test
    void bloodDriesThenStainsAndTheStainLasts() {
        String id = "entity:00000000-0000-4000-8000-000000000030";
        Stain blood = Stain.at(Stain.BLOOD, BloodColor.RED, 0.1, new Stain.Landing(AT, 0.0, null));
        // gaussian 1.0 -> 350 + 35 = 385 s dried
        FakeContext ctx = ctx(Map.of(id, blood), new ScriptedRandom().normal(1.0));
        NextStage.INSTANCE.run(new NextStage.Params(id), ctx);
        assertThat(ctx.entities.get(id).prototype()).isEqualTo(Stain.DRIED);
        assertThat(ctx.result).isEqualTo(new NextStage.Result(Stain.BLOOD, Stain.DRIED, 385.0));

        NextStage.INSTANCE.run(new NextStage.Params(id), ctx);
        assertThat(ctx.entities.get(id).prototype()).isEqualTo(Stain.BLOODSTAIN);
        assertThat(((Stain) ctx.entities.get(id)).radius()).isEqualTo(0.1);

        NextStage.INSTANCE.run(new NextStage.Params(id), ctx);
        assertThat(ctx.result).isEqualTo(new NextStage.Skipped("lasts"));
    }

    @Test
    void somethingThatDoesntAgeIsSkipped() {
        FakeContext ctx = ctx(Map.of(TestArea.PILLAR, TestArea.pillar()), new ScriptedRandom());
        NextStage.INSTANCE.run(new NextStage.Params(TestArea.PILLAR), ctx);
        assertThat(ctx.result).isEqualTo(new NextStage.Skipped("doesn't age"));
    }

    @Test
    void ageLastsItsDurationThenMovesItselfOn() {
        Age age = new Age(NextStage.INSTANCE);
        Entity corpse = corpse(Corpse.FRESH, true);
        assertThat(age.duration(new Age.Params(12.5), TestArea.actor(CORPSE, corpse, Map.of()))).isEqualTo(12.5);
        assertThat(age.onEnd(new Age.Params(12.5), TestArea.actor(CORPSE, corpse, Map.of())))
                .containsExactly(NextStage.INSTANCE.call(new NextStage.Params(CORPSE)));
    }

    @Test
    void everyAgeingStageIsAPrototypeOfAnAgeableClassThatCanAge() {
        Ageing.standard().forEach((prototype, ageing) -> {
            Entity stage = Prototypes.standard().get(prototype);
            assertThat(stage).as(prototype).isInstanceOf(Ageable.class);
            assertThat(stage.actions()).as(prototype).contains("age");
            if (ageing.into() != null) {
                assertThat(Prototypes.standard().get(ageing.into()).getClass()).as(ageing.into())
                        .isEqualTo(stage.getClass());
            }
        });
        assertThat(Ageing.standard()).containsOnlyKeys(Stain.BLOOD, Stain.DRIED, Corpse.FRESH, Corpse.ROTTEN);
    }

    @Test
    void aCorpseWritesWhatItWasAndWhetherItHadBones() {
        Entity read = WorldJson.MODEL.fromJson(WorldJson.MODEL.toJson(corpse(Corpse.ROTTEN, false)), Entity.class);
        assertThat(read).isInstanceOf(Corpse.class);
        assertThat(((Corpse) read).of()).isEqualTo("goblin");
        assertThat(((Corpse) read).bones()).isFalse();
        assertThat(read.name()).isEqualTo("rotten goblin corpse");
    }

    @Test
    void creaturesWithBloodAndBonesHaveABody() {
        for (String creature : new String[] {"goblin", "wild-dog", "mouse"}) {
            assertThat(((Creature) Prototypes.standard().get(creature)).body()).as(creature).isEqualTo(new Body(true));
            assertThat(((Creature) Prototypes.standard().get(creature)).bloodColor()).as(creature)
                    .contains(BloodColor.RED);
        }
    }
}
