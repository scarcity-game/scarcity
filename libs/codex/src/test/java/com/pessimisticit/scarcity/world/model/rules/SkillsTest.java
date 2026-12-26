package com.pessimisticit.scarcity.world.model.rules;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;

import com.pessimisticit.scarcity.world.model.Aptitudes;
import com.pessimisticit.scarcity.world.model.Creature;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.EntityTemplate;
import com.pessimisticit.scarcity.world.model.Growth;
import com.pessimisticit.scarcity.world.model.InvalidAction;
import com.pessimisticit.scarcity.world.model.Position;
import com.pessimisticit.scarcity.world.model.Progression;
import com.pessimisticit.scarcity.world.model.Skills;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** {@code discover-skill}, {@code train} and {@code raise-skill} (docs/creatures.md, "Skills"). */
class SkillsTest {

    private static final String GOBLIN = "entity:00000000-0000-4000-8000-0000000000a1";
    private static final Catalogue CATALOGUE = Catalogue.standard();

    /** A goblin that can train, with two skill points and the given skills. */
    private static FakeContext ctx(Map<String, Double> skills) {
        Map<String, Entity> entities = new HashMap<>(TestArea.seed());
        entities.put(GOBLIN, new EntityTemplate("goblin").at(new Position(5.6, 4.0)).withActions(List.of("train"))
                .withSkills(skills).withSkillPoints(2));
        return new FakeContext(TestArea.ROOM, entities, new ScriptedRandom());
    }

    /** Skills in the order given: {@code Map.of} has none. */
    private static Map<String, Double> ordered(Object... pairs) {
        Map<String, Double> skills = new LinkedHashMap<>();
        for (int i = 0; i < pairs.length; i += 2) {
            skills.put((String) pairs[i], (Double) pairs[i + 1]);
        }
        return skills;
    }

    private static void train(FakeContext ctx, String skill, int points) {
        CATALOGUE.start(Train.specFor(skill, points), new Actor(GOBLIN, ctx.peek(GOBLIN), ctx));
    }

    @Test
    void aNewSkillAppearsAtZeroAfterTheOnesItHasAndAKnownOneIsNotReset() {
        FakeContext ctx = ctx(Map.of("unarmed", 3.0));
        DiscoverSkill.INSTANCE.run(new DiscoverSkill.Params(GOBLIN, "dodging"), ctx);
        assertThat(ctx.result).isEqualTo(new DiscoverSkill.Result(GOBLIN, "dodging"));
        assertThat(ctx.peek(GOBLIN).skills()).containsExactly(Map.entry("unarmed", 3.0), Map.entry("dodging", 0.0));
        DiscoverSkill.INSTANCE.run(new DiscoverSkill.Params(GOBLIN, "unarmed"), ctx);
        assertThat(ctx.result).isEqualTo(new DiscoverSkill.Skipped("known"));
        assertThat(ctx.peek(GOBLIN).skill("unarmed")).isEqualTo(3.0);
        DiscoverSkill.INSTANCE.run(new DiscoverSkill.Params("entity:gone", "dodging"), ctx);
        assertThat(ctx.result).isEqualTo(new DiscoverSkill.Skipped("gone"));
    }

    @Test
    void aSkillNotDiscoveredReadsAsZeroAndIsAbsentFromTheMap() {
        Entity goblin = ctx(Map.of()).peek(GOBLIN);
        assertThat(goblin.skills()).isEmpty();
        assertThat(goblin.skill("swords")).isZero();
    }

    @Test
    void trainingTakesNoTimeAndEndsInRaiseSkill() {
        FakeContext ctx = ctx(Map.of("swords", 0.0));
        assertThat(CATALOGUE.start(Train.specFor("swords", 2), new Actor(GOBLIN, ctx.peek(GOBLIN), ctx))
                .duration(new Actor(GOBLIN, ctx.peek(GOBLIN), ctx))).isZero();
        List<EffectCall<?>> atEnd = new Train(RaiseSkill.INSTANCE).onEnd(new Train.Params("swords", 2),
                new Actor(GOBLIN, ctx.peek(GOBLIN), ctx));
        assertThat(atEnd.getFirst().params()).isEqualTo(new RaiseSkill.Params(GOBLIN, "swords", 2));
    }

    @Test
    void onlyADiscoveredSkillWithEnoughUnspentPointsCanBeTrained() {
        FakeContext ctx = ctx(Map.of("swords", 0.0));
        assertThatThrownBy(() -> train(ctx, "daggers", 1)).isInstanceOf(InvalidAction.class)
                .hasMessageContaining("daggers is not discovered");
        assertThatThrownBy(() -> train(ctx, "swords", 3)).isInstanceOf(InvalidAction.class)
                .hasMessageContaining("more than the 2 unspent");
        assertThatThrownBy(() -> Train.specFor("swords", 0)).hasMessageContaining("points");
        Entity none = ctx.peek(GOBLIN).withSkillPoints(null);
        assertThatThrownBy(() -> CATALOGUE.start(Train.specFor("swords", 1), new Actor(GOBLIN, none, ctx)))
                .hasMessageContaining("more than the 0 unspent");
    }

    @Test
    void raisingSpendsPointsOnTheSkillAndNothingElseRaisesIt() {
        FakeContext ctx = ctx(ordered("swords", 1.5, "dodging", 0.0));
        RaiseSkill.INSTANCE.run(new RaiseSkill.Params(GOBLIN, "swords", 2), ctx);
        assertThat(ctx.result).isEqualTo(new RaiseSkill.Result(GOBLIN, "swords", 2, 1.0, 3.5, 0));
        assertThat(ctx.peek(GOBLIN).skills()).containsExactly(Map.entry("swords", 3.5), Map.entry("dodging", 0.0));
        assertThat(ctx.peek(GOBLIN).skillPoints()).isZero();
    }

    @Test
    void eachPointBuysTheAptitudeInLevelsOfThatSkillOnly() {
        FakeContext ctx = ctx(ordered("swords", 1.0, "dodging", 0.0));
        ctx.update(GOBLIN, goblin -> ((Creature) goblin).withAptitudes(Map.of("swords", 1.5, "dodging", 0.5)));
        RaiseSkill.INSTANCE.run(new RaiseSkill.Params(GOBLIN, "swords", 1), ctx);
        assertThat(ctx.result).isEqualTo(new RaiseSkill.Result(GOBLIN, "swords", 1, 1.5, 2.5, 1));
        RaiseSkill.INSTANCE.run(new RaiseSkill.Params(GOBLIN, "dodging", 1), ctx);
        assertThat(ctx.result).isEqualTo(new RaiseSkill.Result(GOBLIN, "dodging", 1, 0.5, 0.5, 0));
    }

    @Test
    void raisingToughnessScalesMaxHpByItsFactorAndKeepsTheShareOfHp() {
        FakeContext ctx = ctx(ordered("toughness", 0.0));
        ctx.update(GOBLIN, goblin -> goblin.withHp(4.0).withMaxHp(10.0));
        RaiseSkill.INSTANCE.run(new RaiseSkill.Params(GOBLIN, "toughness", 2), ctx);
        double maxHp = 10.0 * (1 + Math.log1p(2.0 / Progression.TOUGHNESS_K));
        assertThat(ctx.peek(GOBLIN).maxHp()).isCloseTo(maxHp, within(1e-9));
        assertThat(ctx.peek(GOBLIN).hp()).as("still 40%").isCloseTo(0.4 * maxHp, within(1e-9));
        assertThat(ctx.peek(GOBLIN).skill("toughness")).isEqualTo(2.0);
    }

    @Test
    void aSpeciesToughnessMultipliesTheHpAMobIsMadeWith() {
        Entity made = new Growth(new EntityTemplate("goblin").at(new Position(1.0, 1.0))
                .withHp(8.0).withMaxHp(8.0).withSkills(Map.of("toughness", 9.0))).toughenedAtMaking();
        assertThat(made.maxHp()).isCloseTo(8.0 * (1 + Math.log(2.0)), within(1e-9));
        assertThat(made.hp()).isEqualTo(made.maxHp());
    }

    @Test
    void aCharactersAptitudesAreItsClassesTimesItsRacesModifiers() {
        Map<String, Double> combined = new Aptitudes(ordered("swords", 1.3, "dodging", 0.9)).times(
                ordered("dodging", 1.2, "unarmed", 1.5));
        assertThat(combined).containsExactly(Map.entry("swords", 1.3), Map.entry("dodging", 0.9 * 1.2),
                Map.entry("unarmed", 1.5));
    }

    @Test
    void anAptitudeAtOrBelowZeroIsRefused() {
        Creature goblin = (Creature) new EntityTemplate("goblin").at(new Position(1.0, 1.0));
        assertThatThrownBy(() -> goblin.withAptitudes(Map.of("swords", 0.0)))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("aptitudes.swords");
    }

    @Test
    void raisingChangesNothingWithoutThePointsOrTheDiscovery() {
        FakeContext ctx = ctx(Map.of("swords", 1.0));
        RaiseSkill.INSTANCE.run(new RaiseSkill.Params(GOBLIN, "swords", 3), ctx);
        assertThat(ctx.result).isEqualTo(new RaiseSkill.Skipped("not enough skill points"));
        RaiseSkill.INSTANCE.run(new RaiseSkill.Params(GOBLIN, "daggers", 1), ctx);
        assertThat(ctx.result).isEqualTo(new RaiseSkill.Skipped("not discovered"));
        RaiseSkill.INSTANCE.run(new RaiseSkill.Params("entity:gone", "swords", 1), ctx);
        assertThat(ctx.result).isEqualTo(new RaiseSkill.Skipped("gone"));
        assertThat(ctx.peek(GOBLIN).skill("swords")).isEqualTo(1.0);
        assertThat(ctx.peek(GOBLIN).skillPoints()).isEqualTo(2);
    }

    @Test
    void skillsAreVariedAboveZeroOnlyInOrder() {
        Entity goblin = ctx(ordered("unarmed", 2.0, "dodging", 0.0, "swords", 4.0)).peek(GOBLIN);
        Entity varied = goblin.withSkills(new Skills(goblin.skills()).varied(new ScriptedRandom().normal(1.0, -1.0)));
        assertThat(varied.skills().keySet()).containsExactly("unarmed", "dodging", "swords");
        assertThat(varied.skill("unarmed")).isEqualTo(2.0 * 1.05, within(1e-12));
        assertThat(varied.skill("dodging")).isZero();
        assertThat(varied.skill("swords")).isEqualTo(4.0 * 0.95, within(1e-12));
    }

    @Test
    void aNegativeSkillIsRefused() {
        Entity goblin = ctx(Map.of()).peek(GOBLIN);
        assertThatThrownBy(() -> goblin.withSkills(Map.of("swords", -1.0))).hasMessageContaining("skills.swords");
    }
}
