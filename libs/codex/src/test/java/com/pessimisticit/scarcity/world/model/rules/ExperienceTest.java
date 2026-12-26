package com.pessimisticit.scarcity.world.model.rules;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import com.pessimisticit.scarcity.world.model.AttributeGains;
import com.pessimisticit.scarcity.world.model.Attributes;
import com.pessimisticit.scarcity.world.model.Creature;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.EntityTemplate;
import com.pessimisticit.scarcity.world.model.Faction;
import com.pessimisticit.scarcity.world.model.Factions;
import com.pessimisticit.scarcity.world.model.Growth;
import com.pessimisticit.scarcity.world.model.Position;
import com.pessimisticit.scarcity.world.model.Progression;
import com.pessimisticit.scarcity.world.model.Prototypes;
import com.pessimisticit.scarcity.world.model.WorldJson;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** {@code experience} and {@code level-up} (docs/action-types.md). */
class ExperienceTest {

    private static final String DEAD = "entity:00000000-0000-4000-8000-0000000000d0";
    private static final String HIGH = "entity:00000000-0000-4000-8000-0000000000a1";
    private static final String LOW = "entity:00000000-0000-4000-8000-0000000000a2";
    private static final String ALLY = "entity:00000000-0000-4000-8000-0000000000a3";
    private static final String MOUSE = "entity:00000000-0000-4000-8000-0000000000a4";

    private static Entity goblin(double level) {
        Entity goblin = new EntityTemplate("goblin").at(new Position(1.0, 1.0));
        Attributes own = goblin.attributes();
        return goblin.withAttributes(new Attributes(level, own.strength(), own.dexterity(), own.intelligence()));
    }

    /**
     * Goblins hostile to mice (the standard relations) at levels given, and a mouse (vermin, hostile to no one); the
     * dead is a player.
     */
    private static FakeContext context(Map<String, Entity> goblins) {
        Map<String, Entity> all = new HashMap<>(TestArea.seed());
        all.putAll(goblins);
        return new FakeContext(TestArea.ROOM, all, new ScriptedRandom());
    }

    private static Experience.Result run(FakeContext ctx, double deadLevel) {
        Experience.INSTANCE.run(new Experience.Params(DEAD, "player", deadLevel), ctx);
        return (Experience.Result) ctx.result;
    }

    @Test
    void aKillIsWorthTheExactLevelOfTheDead() {
        double rat = gain(Prototypes.standard().get("giant-rat").attributes().level());
        double jackal = gain(Prototypes.standard().get("jackal").attributes().level());
        assertThat(rat).isPositive().isLessThan(jackal / 2);
        assertThat(gain(0.97)).isLessThan(gain(1.0));
        assertThat(gain(1.0)).isLessThan(gain(1.04));
    }

    /** What the death of one of {@code deadLevel} adds to the level of a lone goblin of level 1. */
    private static double gain(double deadLevel) {
        return run(context(Map.of(HIGH, goblin(1.0))), deadLevel).recipients().getFirst().levelAfter() - 1.0;
    }

    @Test
    void aDeathPassesOnTheExactLevel() {
        // The one draw is the corpse's wait.
        FakeContext ctx = new FakeContext(TestArea.ROOM, Map.of(HIGH, goblin(2.37)), new ScriptedRandom().normal(0.0));
        Die.INSTANCE.run(new Die.Params(HIGH), ctx);
        assertThat(ctx.triggered.stream().map(call -> (Object) call.params()).toList())
                .contains(new Experience.Params(HIGH, "goblin", 2.37));
    }

    @Test
    void paramsWithAWholeLevelStillRead() {
        String json = "{\"dead\": \"" + DEAD + "\", \"side\": \"goblin\", \"level\": 2}";
        assertThat(WorldJson.MODEL.fromJson(json, Experience.Params.class))
                .isEqualTo(new Experience.Params(DEAD, "goblin", 2.0));
    }

    @Test
    void theWorthIsSplitByTheCubeOfTheExactLevelAmongAllTheHostileNotOnlyTheFighters() {
        FakeContext ctx = context(Map.of(HIGH, goblin(2.5), LOW, goblin(0.5)));
        Experience.Result result = run(ctx, 4);
        assertThat(result.worth()).isEqualTo(16.0);
        assertThat(result.totalWeight()).isEqualTo(15.75);
        Experience.Recipient high = result.recipients().stream()
                .filter(part -> part.entity().equals(HIGH)).findFirst().orElseThrow();
        Experience.Recipient low = result.recipients().stream()
                .filter(part -> part.entity().equals(LOW)).findFirst().orElseThrow();
        assertThat(high.weight()).isEqualTo(15.625);
        assertThat(high.share()).isCloseTo(16.0 * 15.625 / 15.75, within(1e-12));
        assertThat(low.share()).isCloseTo(16.0 * 0.125 / 15.75, within(1e-12));
        assertThat(high.levelBefore()).isEqualTo(2.5);
        assertThat(high.levelAfter()).isCloseTo(new Progression(2.5).advance(high.share()), within(1e-12));
        assertThat(ctx.peek(HIGH).attributes().level()).isEqualTo(high.levelAfter());
        assertThat(ctx.peek(LOW).attributes().level()).isEqualTo(low.levelAfter());
    }

    @Test
    void onlyThoseHostileToTheDeadGain() {
        Entity mouse = new EntityTemplate("mouse").at(new Position(2.0, 2.0));
        FakeContext ctx = context(Map.of(HIGH, goblin(1.0), MOUSE, mouse));
        Experience.Result result = run(ctx, 1);
        assertThat(result.recipients()).extracting(Experience.Recipient::entity).containsExactly(HIGH);
        assertThat(ctx.peek(MOUSE)).isEqualTo(mouse);
    }

    @Test
    void theGamesOwnRelationsDecideWhoGains() {
        // In this game goblins are hostile to vermin and no longer to players; mice are hostile to nothing.
        Factions relations = new Factions(Map.of("goblin", new Faction(List.of("vermin")), "vermin",
                new Faction(List.of())));
        Entity mouse = new EntityTemplate("mouse").at(new Position(2.0, 2.0));

        FakeContext verminDies = context(Map.of(HIGH, goblin(1.0), MOUSE, mouse));
        verminDies.factions = relations;
        Experience.INSTANCE.run(new Experience.Params(DEAD, "vermin", 1), verminDies);
        assertThat(((Experience.Result) verminDies.result).recipients()).extracting(Experience.Recipient::entity)
                .containsExactly(HIGH);

        FakeContext playerDies = context(Map.of(HIGH, goblin(1.0)));
        playerDies.factions = relations;
        Experience.INSTANCE.run(new Experience.Params(DEAD, "player", 1), playerDies);
        assertThat(((Experience.Result) playerDies.result).recipients()).as("standard foe, not this game's").isEmpty();
        assertThat(playerDies.peek(HIGH).attributes().level()).isEqualTo(1.0);
        assertThat(playerDies.triggered).isEmpty();

        FakeContext allyDies = context(Map.of(HIGH, goblin(1.0)));
        allyDies.factions = relations;
        Experience.INSTANCE.run(new Experience.Params(DEAD, "goblin", 1), allyDies);
        assertThat(((Experience.Result) allyDies.result).recipients()).as("an ally by the game").isEmpty();
    }

    @Test
    void aFoeOfTheDeadGainsWhateverItsFaction() {
        Entity mouse = new EntityTemplate("mouse").at(new Position(2.0, 2.0)).withFoe(DEAD);
        FakeContext ctx = context(Map.of(MOUSE, mouse));
        assertThat(run(ctx, 1).recipients()).extracting(Experience.Recipient::entity).containsExactly(MOUSE);
    }

    @Test
    void aLevelIsTriggeredForEachWholeLevelCrossed() {
        FakeContext ctx = context(Map.of(HIGH, goblin(1.5)));
        // A level 8 kill, worth 64, to the only goblin: 1.5 -> past 2 and 3 (5 + 56.6 of the 64 spent), carrying on at
        // level 3.
        Experience.Result result = run(ctx, 8);
        double after = result.recipients().getFirst().levelAfter();
        assertThat(new Progression(after).characterLevel()).isGreaterThanOrEqualTo(3);
        assertThat(ctx.triggered.stream().map(call -> (Object) call.params()).toList()).containsExactly(
                new LevelUp.Params(HIGH, 2), new LevelUp.Params(HIGH, 3));
    }

    @Test
    void noRecipientsIsAnEmptyResult() {
        FakeContext ctx = context(Map.of());
        Experience.Result result = run(ctx, 3);
        assertThat(result.recipients()).isEmpty();
        assertThat(ctx.triggered).isEmpty();
    }

    @Test
    void aLevelUpGivesSkillPointsAndRaisesMaxHpKeepingTheShareOfHp() {
        Entity hurt = goblin(2.0).withHp(3.0).withMaxHp(10.0).withHpPerLevel(1.5).withSkillPoints(1);
        FakeContext ctx = context(Map.of(HIGH, hurt));
        LevelUp.INSTANCE.run(new LevelUp.Params(HIGH, 3), ctx);
        Entity after = ctx.peek(HIGH);
        assertThat(after.skillPoints()).isEqualTo(3);
        assertThat(after.maxHp()).isEqualTo(11.5);
        assertThat(after.hp()).as("still 30%").isEqualTo(3.45);
        assertThat(ctx.result).isEqualTo(new LevelUp.Result(HIGH, 3, 3, 11.5, 3.45, 1.5, null, null));
    }

    private static Entity sixOfTen() {
        return goblin(2.0).withHp(6.0).withMaxHp(10.0);
    }

    @Test
    void aRaisedMaxHpKeepsTheShareOfHp() {
        Entity raised = new Growth(new Growth(sixOfTen()).withMaxHp(12.0)).withMaxHp(15.0);
        assertThat(raised.maxHp()).isEqualTo(15.0);
        assertThat(raised.hp()).isCloseTo(9.0, within(1e-9));
        Entity whole = new Growth(sixOfTen().withHp(10.0)).withMaxHp(10.7);
        assertThat(whole.hp()).as("whole stays whole").isEqualTo(whole.maxHp());
    }

    @Test
    void aLoweredMaxHpOnlyCapsHp() {
        assertThat(new Growth(sixOfTen()).withMaxHp(8.0).hp()).isEqualTo(6.0);
        Entity capped = new Growth(sixOfTen()).withMaxHp(5.0);
        assertThat(capped.hp()).isEqualTo(5.0);
        assertThat(capped.maxHp()).isEqualTo(5.0);
    }

    @Test
    void aLevelsHpIsTimesTheToughnessFactor() {
        Entity tough = goblin(2.0).withHp(10.0).withMaxHp(10.0).withHpPerLevel(2.0)
                .withSkills(Map.of(Progression.TOUGHNESS, 9.0));
        FakeContext ctx = context(Map.of(HIGH, tough));
        LevelUp.INSTANCE.run(new LevelUp.Params(HIGH, 3), ctx);
        assertThat(ctx.peek(HIGH).maxHp()).isCloseTo(10.0 + 2.0 * (1 + Math.log(2.0)), within(1e-9));
    }

    @Test
    void aLevelUpAddsTheAttributeGainsAndKeepsTheLevel() {
        Entity growing = ((Creature) goblin(2.0)).withAttributeGains(new AttributeGains(0.5, 0.25, 0.0));
        Attributes before = growing.attributes();
        FakeContext ctx = context(Map.of(HIGH, growing));
        LevelUp.INSTANCE.run(new LevelUp.Params(HIGH, 3), ctx);
        Attributes after = ctx.peek(HIGH).attributes();
        assertThat(after).isEqualTo(new Attributes(2.0, before.strength() + 0.5, before.dexterity() + 0.25,
                before.intelligence()));
        assertThat(((LevelUp.Result) ctx.result).attributesGained()).isEqualTo(new AttributeGains(0.5, 0.25, 0.0));
        assertThat(((LevelUp.Result) ctx.result).attributes()).isEqualTo(after);
    }

    @Test
    void withoutMaxHpOrHpPerLevelTheCurrentHpIsTheBaseAndATenthIsGained() {
        Entity bare = goblin(2.0).withHp(20.0).withMaxHp(null).withHpPerLevel(null);
        FakeContext ctx = context(Map.of(HIGH, bare));
        LevelUp.INSTANCE.run(new LevelUp.Params(HIGH, 3), ctx);
        assertThat(ctx.peek(HIGH).maxHp()).isEqualTo(22.0);
        assertThat(ctx.peek(HIGH).hp()).isEqualTo(22.0);
        assertThat(ctx.peek(HIGH).skillPoints()).isEqualTo(Progression.SKILL_POINTS_PER_LEVEL);
    }

    @Test
    void aGoneEntityIsSkipped() {
        FakeContext ctx = context(Map.of());
        LevelUp.INSTANCE.run(new LevelUp.Params(ALLY, 2), ctx);
        assertThat(ctx.result).isEqualTo(new LevelUp.Skipped("gone"));
        assertThat(ctx.triggered).isEmpty();
    }
}
