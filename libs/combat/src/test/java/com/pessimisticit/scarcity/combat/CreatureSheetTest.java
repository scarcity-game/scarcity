package com.pessimisticit.scarcity.combat;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import com.pessimisticit.scarcity.world.model.Area;
import com.pessimisticit.scarcity.world.model.Attributes;
import com.pessimisticit.scarcity.world.model.Capacity;
import com.pessimisticit.scarcity.world.model.Creature;
import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Equipment;
import com.pessimisticit.scarcity.world.model.Growth;
import com.pessimisticit.scarcity.world.model.Item;
import com.pessimisticit.scarcity.world.model.ItemPrototypes;
import com.pessimisticit.scarcity.world.model.Npc;
import com.pessimisticit.scarcity.world.model.Position;
import com.pessimisticit.scarcity.world.model.Progression;
import com.pessimisticit.scarcity.world.model.Protection;
import com.pessimisticit.scarcity.world.model.Prototypes;
import com.pessimisticit.scarcity.world.model.Span;
import com.pessimisticit.scarcity.world.model.TimedEffect;
import com.pessimisticit.scarcity.world.model.Toughness;
import com.pessimisticit.scarcity.world.model.character.Characters;
import com.pessimisticit.scarcity.world.model.mob.Mobs;
import com.pessimisticit.scarcity.world.model.rules.Action;
import com.pessimisticit.scarcity.world.model.rules.Actor;
import com.pessimisticit.scarcity.world.model.rules.Break;
import com.pessimisticit.scarcity.world.model.rules.Breakdown;
import com.pessimisticit.scarcity.world.model.rules.Breakdown.Operation;
import com.pessimisticit.scarcity.world.model.rules.CreateItem;
import com.pessimisticit.scarcity.world.model.rules.Description;
import com.pessimisticit.scarcity.world.model.rules.DiscoverSkill;
import com.pessimisticit.scarcity.world.model.rules.EffectCall;
import com.pessimisticit.scarcity.world.model.rules.FakeContext;
import com.pessimisticit.scarcity.world.model.rules.Hearing;
import com.pessimisticit.scarcity.world.model.rules.Noise;
import com.pessimisticit.scarcity.world.model.rules.ScriptedRandom;
import com.pessimisticit.scarcity.world.model.rules.Settle;
import com.pessimisticit.scarcity.world.model.rules.Stack;
import com.pessimisticit.scarcity.world.model.rules.Step;
import com.pessimisticit.scarcity.world.model.rules.TestArea;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import tools.jackson.databind.JsonNode;

/** The sheet's numbers are those of the rules that use them. */
class CreatureSheetTest {

    private static final String SELF = "entity:00000000-0000-4000-8000-000000000020";
    private static final String OTHER = "entity:00000000-0000-4000-8000-000000000021";
    private static final double STRUCK_AT = 10.0;
    private static final List<String> KIT =
            List.of("short-sword", "buckler", "leather-cap", "leather-armour", "pebble");

    private static Map<String, Double> skills() {
        Map<String, Double> skills = new LinkedHashMap<>();
        skills.put("swords", 2.0);
        skills.put("unarmed", 0.5);
        skills.put("throwing", 1.0);
        skills.put("dodging", 1.5);
        skills.put("armour", 3.0);
        skills.put("shields", 4.0);
        skills.put("toughness", 5.0);
        skills.put("listening", 2.5);
        return skills;
    }

    private static Creature goblin() {
        return (Creature) Prototypes.standard().get("goblin").withPosition(new Position(5.0, 4.0))
                .withAttributes(new Attributes(2.31, 4.1, 3.9, 4.0)).withSkills(Map.of());
    }

    /**
     * A goblin of every kind of skill, hide of 1, 2 and 0, struck to 3 hp when the area's time was
     * {@link #STRUCK_AT}.
     */
    private static Creature skilled() {
        Creature tough = (Creature) new Growth(goblin().withSkills(skills())).toughenedAtMaking();
        return tough.withNaturalProtection(new Protection(1.0, 2.0, 0.0)).struck(3.0, STRUCK_AT);
    }

    /** {@code creature} with the {@link #KIT} equipped, facing one like it, at {@code time}. */
    private static FakeContext armed(Creature creature, double time) {
        List<Item> items = KIT.stream().map(ItemPrototypes.standard()::get)
                .map(item -> item.slots().isEmpty() ? item : (Item) item.withEquipped(true)).toList();
        FakeContext ctx = context(new Equipment(creature, items).refreshed(0.0), time);
        items.forEach(item -> ctx.createItem(SELF, item));
        return ctx;
    }

    private static FakeContext context(Entity entity, double time) {
        return new FakeContext(new Area("Test room", time), Map.of(SELF, entity, OTHER, goblin()),
                new ScriptedRandom().uniform(0.9).normal(3.0, 0.0));
    }

    private static CreatureSheet sheet(FakeContext ctx) {
        return CreatureSheet.of(ctx, SELF, Combat.standard());
    }

    private static MeleeAttack.Result blow(FakeContext ctx, String source, String target, String shield) {
        new MeleeAttack(Damage.INSTANCE, DiscoverSkill.INSTANCE, Noise.INSTANCE)
                .run(new MeleeAttack.Params(source, target, shield), ctx);
        return (MeleeAttack.Result) ctx.result;
    }

    private static StatEffects.Stat stat(CreatureSheet sheet, String name) {
        return sheet.stats().stream().filter(stat -> stat.stat().equals(name)).findFirst().orElseThrow();
    }

    private static double effect(CreatureSheet sheet, String stat, String effect) {
        return stat(sheet, stat).effects().stream().filter(each -> each.effect().equals(effect)).findFirst()
                .orElseThrow().breakdown().value();
    }

    private static Description action(CreatureSheet sheet, String action) {
        return sheet.actions().stream().filter(each -> each.action().equals(action))
                .findFirst().orElseThrow().description();
    }

    private static double fact(Description description, String fact) {
        return description.facts().stream().filter(each -> each.fact().equals(fact)).findFirst().orElseThrow()
                .breakdown().value();
    }

    /** How loud the noise is that {@code effects} make. */
    private static double loudness(List<EffectCall<?>> effects) {
        return effects.stream().map(call -> (Record) call.params()).filter(Noise.Params.class::isInstance)
                .map(Noise.Params.class::cast).findFirst().orElseThrow().loudness();
    }

    private static double apply(String operation, double before, double value) {
        return switch (operation) {
            case "base" -> value;
            case "add" -> before + value;
            case "subtract" -> before - value;
            case "multiply" -> before * value;
            case "divide" -> before / value;
            case "power" -> Math.pow(before, value);
            case "soft" -> Math.log(1 + before / value);
            default -> throw new AssertionError(operation);
        };
    }

    /**
     * Checks that the steps of every breakdown under {@code node} come to its value and its sources add up to it, and
     * returns how many there are.
     */
    private static int combined(JsonNode node) {
        int found = 0;
        if (node.has("value") && node.has("steps") && !node.has("label")) {
            double result = Double.NaN;
            for (JsonNode step : node.get("steps")) {
                result = apply(step.get("operation").asString(), result, step.get("value").asDouble());
                assertThat(step.get("result").asDouble()).as(step.toString()).isCloseTo(result, within(1e-9));
            }
            assertThat(node.get("value").asDouble()).as(node.toString()).isCloseTo(result, within(1e-9));
            assertThat(node.get("sources").valueStream().mapToDouble(source -> source.get("adds").asDouble()).sum())
                    .as(node.toString()).isCloseTo(result, within(1e-9));
            found++;
        }
        for (JsonNode child : node) {
            found += combined(child);
        }
        return found;
    }

    @Test
    void theStepsOfEveryBreakdownCombineToItsNumber() {
        Stream.of(armed(skilled(), 15.0), context(skilled(), 15.0), context(goblin(), 15.0),
                context(goblin().withSpeed(null), 15.0), armed(affected(16.0), 15.0)).forEach(ctx ->
                assertThat(combined(TestArea.PLAIN.valueToTree(sheet(ctx)))).isGreaterThan(20));
    }

    @Test
    void whatEachSourceAddsIsInTheUnitOfTheTotal() {
        CreatureSheet sheet = sheet(context(skilled(), 15.0));
        Breakdown maxHp = sheet.health().maxHp();
        double body = maxHp.sources().getFirst().adds();
        double strength = effect(sheet, "strength", "max-hp-factor");

        assertThat(maxHp.sources()).extracting(Breakdown.Source::label).startsWith("body", "strength", "dexterity");
        assertThat(maxHp.sources().get(1).share()).isEqualTo(strength);
        assertThat(maxHp.sources().get(1).adds()).as("hp").isCloseTo(body * strength, within(1e-9));
        assertThat(sheet.defence().evasion().sources()).filteredOn(source -> source.label().equals("encumbrance"))
                .allSatisfy(source -> assertThat(source.adds()).as("weight lessens evasion").isNegative());
    }

    @Test
    void everyMobHasASheetWhoseStepsCombine() {
        assertThat(Mobs.standard().all().values()).allSatisfy(mob -> assertThat(combined(TestArea.PLAIN.valueToTree(
                sheet(context(mob.withPosition(new Position(5.0, 4.0)), 15.0))))).isGreaterThan(20));
    }

    @Test
    void aSkillSaysWhatATrainingMakesOfIt() {
        CreatureSheet sheet = sheet(context(skilled(), 15.0));
        assertThat(sheet.skills()).extracting(CreatureSheet.SkillSheet::skill)
                .containsExactlyElementsOf(skills().keySet());
        assertThat(sheet.skills()).allSatisfy(skill -> {
            Entity trained = new Growth(skilled().withSkillPoints(1)).raised(skill.skill(), 1);
            assertThat(skill.now().level()).isEqualTo(skills().get(skill.skill()));
            assertThat(skill.trained().level()).isEqualTo(trained.skill(skill.skill()));
        });
        assertThat(sheet.skills().getFirst().now().factor())
                .isCloseTo(1 + Math.log(1 + 2.0 / 9.0), within(1e-12));
    }

    @Test
    void aBlowIsTheRulesOwn() {
        FakeContext ctx = armed(skilled(), 15.0);
        CreatureSheet sheet = sheet(ctx);
        Description strike = action(sheet, "strike");
        MeleeAttack.Result result = blow(ctx, SELF, OTHER, null);
        assertThat(strike.blow().weapon()).isEqualTo("short sword");
        assertThat(strike.blow().accuracy().value()).isEqualTo(result.accuracy().value());
        assertThat(effect(sheet, "strength", "blow-damage")).isEqualTo(result.force().attributes())
                .isEqualTo(effect(sheet, "dexterity", "blow-damage"));
        assertThat(effect(sheet, "swords", "blow-damage")).isEqualTo(result.force().skill());
        assertThat(effect(sheet, "dexterity", "accuracy")).isEqualTo(result.accuracy().dexterity());
        Damage.Params drawn = ctx.triggered.stream().map(call -> call.params()).filter(Damage.Params.class::isInstance)
                .map(Damage.Params.class::cast).findFirst().orElseThrow();
        assertThat(strike.blow().damageDraw().mode()).isEqualTo(result.force().mode());
        assertThat(strike.blow().damageDraw().mean().value()).as("dexterity adds more than strength keeps")
                .isGreaterThan(result.force().mode());
        assertThat(result.crushing()).isTrue();
        assertThat(strike.blow().damageDraw().left())
                .isCloseTo(drawn.left() / MeleeAttack.CRUSHING_DAMAGE, within(1e-12));
        assertThat(strike.blow().damageDraw().right())
                .isCloseTo(drawn.right() / MeleeAttack.CRUSHING_DAMAGE, within(1e-12));
        assertThat(MeleeAttack.DAMAGE_SD / effect(sheet, "strength", "blow-damage-below"))
                .isEqualTo(result.force().left());
        assertThat(MeleeAttack.DAMAGE_SD * effect(sheet, "dexterity", "blow-damage-above"))
                .isEqualTo(result.force().right());
        assertThat(strike.blow().damageDraw().min()).isEqualTo(drawn.min());
        assertThat(strike.blow().damageDraw().max()).isEqualTo(drawn.max());
        assertThat(strike.blow().damageTypes()).isEqualTo(drawn.damageTypes());
        assertThat(fact(strike, "loudness"))
                .as("a hit").isEqualTo(loudness(ctx.triggered));
        assertThat(fact(strike, "reach")).isEqualTo(new Arms(ctx.peek(SELF)).reach());
        assertThat(fact(strike, "duration")).isEqualTo(new Strike(null, null)
                .duration(new Strike.Params(OTHER), new Actor(SELF, ctx.peek(SELF), ctx)));
    }

    @Test
    void whatAttributesMakeOfAThrowIsTheRulesOwn() {
        FakeContext ctx = armed(skilled(), 15.0);
        String pebble = ctx.itemsIn(SELF).stream().filter(id -> ctx.peekItem(id).throwable())
                .findFirst().orElseThrow();
        assertThat(Throw.RANGE * effect(sheet(ctx), "strength", "throw-range"))
                .isEqualTo(Missile.of(ctx, SELF, pebble).range());
        assertThat(stat(sheet(context(skilled(), 15.0)), "strength").effects())
                .extracting(StatEffects.StatEffect::effect)
                .as("nothing to throw").doesNotContain("throw-range", "throw-damage").contains("blow-damage");
    }

    @Test
    void aThrowIsTheRulesOwn() {
        FakeContext ctx = armed((Creature) skilled().withActions(List.of("throw")), 15.0);
        String pebble = ctx.itemsIn(SELF).stream().filter(id -> ctx.peekItem(id).throwable()).findFirst().orElseThrow();
        Description thrown = action(sheet(ctx), "throw");
        ThrowOdds odds = ThrowOdds.of(ctx, SELF, OTHER, pebble);
        Settle settle = new Settle(CreateItem.INSTANCE, Stack.INSTANCE);
        new LineAttack(Damage.INSTANCE, DiscoverSkill.INSTANCE, settle, new Break(settle), Noise.INSTANCE)
                .run(new LineAttack.Params(SELF, OTHER, pebble), ctx);
        LineAttack.Result result = (LineAttack.Result) ctx.result;
        assertThat(thrown.blow().weapon()).isEqualTo("pebble");
        assertThat(thrown.blow().accuracy().value()).isEqualTo(result.accuracy().value());
        assertThat(thrown.blow().damageDraw().mode()).isEqualTo(result.force().mode());
        assertThat(fact(thrown, "loudness")).isEqualTo(loudness(ctx.triggered));
        assertThat(fact(thrown, "reach")).isEqualTo(odds.range());
        assertThat(fact(thrown, "duration")).isEqualTo(odds.duration());
    }

    @Test
    void dexterityAddsNothingToABlowWithoutFinesse() {
        assertThat(stat(sheet(context(skilled(), 15.0)), "dexterity").effects())
                .extracting(StatEffects.StatEffect::effect)
                .doesNotContain("blow-damage").contains("accuracy");
    }

    @Test
    void aBashIsTheRulesOwn() {
        FakeContext ctx = armed(skilled(), 15.0);
        Description bash = action(sheet(ctx), "bash");
        MeleeAttack.Result result = blow(ctx, SELF, OTHER, Bash.shieldOf(SELF, ctx).orElseThrow());
        assertThat(bash.blow().accuracy().value()).isEqualTo(result.accuracy().value());
        assertThat(bash.blow().damageDraw().mode()).isEqualTo(result.force().mode());
        assertThat(fact(bash, "duration"))
                .isEqualTo(new Bash(null).duration(new Bash.Params(OTHER), new Actor(SELF, ctx.peek(SELF), ctx)));
    }

    @Test
    void evasionIsTheRulesOwnWithTheShieldAndTheLoad() {
        FakeContext ctx = armed(skilled(), 15.0);
        CreatureSheet sheet = sheet(ctx);
        MeleeAttack.Evasion evasion = blow(ctx, OTHER, SELF, null).evasion();
        assertThat(sheet.defence().evasion().value()).isEqualTo(evasion.value());
        assertThat(sheet.defence().shield().value()).isEqualTo(evasion.shield()).isGreaterThan(1.0);
        assertThat(effect(sheet, "worn", "evasion")).isEqualTo(evasion.encumbrance()).isGreaterThan(1.0);
        assertThat(sheet.defence().pieces()).extracting(Defence.Piece::name)
                .containsExactly("buckler", "leather cap", "leather armour");
    }

    /** {@link #skilled}, every number a timed effect may change doubled, and a little mending, until {@code until}. */
    private static Creature affected(double until) {
        Map<Capacity, Double> changes = Arrays.stream(Capacity.values()).collect(Collectors.toMap(each -> each,
                each -> each == Capacity.MENDING ? 0.01 : 2.0));
        return skilled().withEffect(new TimedEffect("everything", null, changes, null, Span.of(until)), 0.0);
    }

    @Test
    void whatWorksOnItForAWhileChangesTheRulesAndTheSheetAlike() {
        FakeContext plain = armed(skilled(), 15.0);
        FakeContext ctx = armed(affected(16.0), 15.0);
        CreatureSheet sheet = sheet(ctx);
        StrikeOdds odds = StrikeOdds.of(ctx, SELF, OTHER);
        StrikeOdds usual = StrikeOdds.of(plain, SELF, OTHER);
        assertThat(odds.duration()).as("quicker, and the weapon is lighter for the strong")
                .isLessThan(usual.duration() / 2)
                .isEqualTo(fact(action(sheet, "strike"), "duration"));
        MeleeAttack.Result given = blow(ctx, SELF, OTHER, null);
        MeleeAttack.Result taken = blow(armed(affected(16.0), 15.0), OTHER, SELF, null);
        assertThat(given.accuracy().effects()).isEqualTo(2.0);
        assertThat(given.accuracy().value()).isEqualTo(action(sheet, "strike").blow().accuracy().value());
        assertThat(given.force().mode()).isEqualTo(action(sheet, "strike").blow().damageDraw().mode())
                .isGreaterThan(blow(plain, SELF, OTHER, null).force().mode());
        assertThat(taken.evasion().value()).isEqualTo(sheet.defence().evasion().value());
        assertThat(taken.evasion().encumbrance()).as("the strong are less encumbered")
                .isLessThan(blow(armed(skilled(), 15.0), OTHER, SELF, null).evasion().encumbrance());
        assertThat(stat(sheet, "strength").value()).isEqualTo(2 * skilled().attributes().strength());
        assertThat(sheet.senses().vision().value()).isEqualTo(2 * skilled().vision());
        assertThat(sheet.senses().hearing().value()).as("doubled, and more by the intelligence that is")
                .isEqualTo(new Hearing(affected(16.0), 15.0).keenness())
                .isGreaterThan(2 * new Hearing(skilled(), 15.0).keenness());
        assertThat(affected(16.0).hpPerSecond(15.0)).isGreaterThan(skilled().hpPerSecond());
        assertThat(sheet.health().hpPerSecond().value()).as("and the mending")
                .isCloseTo(0.01 + affected(16.0).hpPerSecond(15.0), within(1e-12));
    }

    @Test
    void anEffectThatHasEndedIsAsIfItHadNeverBeen() {
        CreatureSheet over = sheet(armed(affected(15.0), 15.0));
        CreatureSheet never = sheet(armed(skilled(), 15.0));
        assertThat(over.health().hp()).as("what it regained meanwhile stays").isGreaterThan(never.health().hp());
        assertThat(over).usingRecursiveComparison().ignoringFields("health").isEqualTo(never);
        assertThat(over.health().hpPerSecond()).isEqualTo(never.health().hpPerSecond());
        assertThat(StrikeOdds.of(armed(affected(15.0), 15.0), SELF, OTHER))
                .isEqualTo(StrikeOdds.of(armed(skilled(), 15.0), SELF, OTHER));
        assertThat(blow(armed(affected(15.0), 15.0), OTHER, SELF, null))
                .isEqualTo(blow(armed(skilled(), 15.0), OTHER, SELF, null));
    }

    private static Stream<Creature> armoured() {
        return Stream.of(skilled(), affected(16.0));
    }

    @ParameterizedTest
    @MethodSource("armoured")
    void whatArmourStopsIsWhatTheDamageRuleTakesOff(Creature creature) {
        FakeContext ctx = armed(creature, 15.0);
        for (Defence.Mitigation mitigation : sheet(ctx).defence().mitigation()) {
            DamageTypes types = new DamageTypes(mitigation.damageType().equals("slashing") ? 1 : 0,
                    mitigation.damageType().equals("piercing") ? 1 : 0,
                    mitigation.damageType().equals("bludgeoning") ? 1 : 0);
            FakeContext struck = armed((Creature) creature.withMaxHp(1000.0).withHp(1000.0), 15.0);
            // The draw is 3 sd above its mean: 9 + 3 x 1/3.
            Damage.INSTANCE.run(new Damage.Params(SELF, new Position(1.0, 1.0), mitigation.blow() - 1.0, 1.0 / 3,
                    1.0 / 3, 0.0, Double.MAX_VALUE, types, null), struck);
            double taken = ((Damage.Result) struck.result).taken();
            assertThat(mitigation.stopped().value()).isCloseTo(mitigation.blow() - taken, within(1e-9)).isPositive();
        }
    }

    @Test
    void everyStatDoesSomething() {
        assertThat(sheet(armed(skilled(), 15.0)).stats()).hasSize(5 + skills().size())
                .allSatisfy(stat -> assertThat(stat.effects()).as(stat.stat()).isNotEmpty());
    }

    private static double stepLoudness(Entity walker) {
        return loudness(Step.INSTANCE.onStart(new Step.Params(new Position(6.0, 4.0)),
                TestArea.actor(SELF, walker, Map.of())));
    }

    @Test
    void howMuchQuieterDexterityMakesAStepIsTheRulesOwn() {
        Entity walker = new Npc("walker", "walker").withPosition(new Position(5.0, 4.0)).withMass(70_000.0)
                .withRadius(0.3).withSpeed(1.0).withActions(List.of("step", "yell"));
        Entity dexterous = walker.withAttributes(goblin().attributes());
        assertThat(stepLoudness(walker) / stepLoudness(dexterous))
                .isCloseTo(effect(sheet(context(dexterous, 15.0)), "dexterity", "step-noise"), within(1e-12))
                .isGreaterThan(1.0);
        Description step = action(sheet(context(dexterous, 15.0)), "step");
        assertThat(fact(step, "loudness")).isEqualTo(stepLoudness(dexterous));
        assertThat(fact(step, "reach")).isEqualTo(dexterous.stepLimit());
    }

    @Test
    void aMobsStepIsSilentAndSaysNothingOfNoise() {
        assertThat(action(sheet(context(goblin(), 15.0)), "step").facts()).extracting(Description.Fact::fact)
                .doesNotContain("loudness");
    }

    @Test
    void everyActionACharacterOrAMobCanTakeDescribesItself() {
        List<Action<?>> actions = Stream.of(Characters.ACTIONS.stream(), Stream.of("bash", "throw"),
                Mobs.standard().all().values().stream().flatMap(mob -> mob.actions().stream()))
                .flatMap(names -> names).distinct().<Action<?>>map(name -> Combat.standard().action(name).orElseThrow())
                .toList();
        Actor self = TestArea.actor(SELF, skilled(), Map.of());
        assertThat(actions).hasSizeGreaterThan(9).allSatisfy(action ->
                assertThat(action.describe(self).effects()).as(action.name()).isNotEmpty());
    }

    @Test
    void hearingIsTheRulesOwn() {
        CreatureSheet sheet = sheet(context(skilled(), 15.0));
        assertThat(effect(sheet, "intelligence", "hearing") * effect(sheet, "listening", "hearing"))
                .isEqualTo(new Hearing(skilled(), 15.0).keenness()).isGreaterThan(1.0);
    }

    @Test
    void anUndiscoveredSkillIsNowhereInTheSheet() {
        String json = TestArea.PLAIN.valueToTree(sheet(armed(goblin(), 15.0))).toString();
        assertThat(json).contains("\"strength\"")
                .doesNotContain("dodging", "toughness", "listening", "shields\",\"name", "\"skill\",\"name");
    }

    @Test
    void healthJustAfterABlowComesBackAtItsRateAndTheTimeLandsOnWhole() {
        Health health = sheet(context(skilled(), STRUCK_AT)).health();
        Creature creature = skilled();
        assertThat(health.hp()).isEqualTo(3.0);
        assertThat(health.hpPerSecond().value()).isEqualTo(creature.hpPerSecond());
        assertThat(creature.asOf(STRUCK_AT + health.secondsUntilWhole()).hp()).isEqualTo(creature.maxHp());
        assertThat(creature.asOf(STRUCK_AT + health.secondsUntilWhole() - 1e-6).hp()).isLessThan(creature.maxHp());
    }

    @Test
    void hpIsAsOfTheAreasTime() {
        Health later = sheet(context(skilled(), STRUCK_AT + 30.0)).health();
        assertThat(later.hp()).isEqualTo(skilled().asOf(STRUCK_AT + 30.0).hp()).isGreaterThan(3.0);
        assertThat(later.maxHp().value()).isEqualTo(skilled().maxHp());
        assertThat(later.maxHp().steps().getLast().operation()).isEqualTo(Operation.MULTIPLY);
        assertThat(effect(sheet(context(skilled(), 40.0)), "toughness", "max-hp"))
                .isEqualTo(new Toughness(5.0).factor());
    }

    @Test
    void aWholeOneHasItsRateAndNoTimeToWaitFor() {
        Health health = sheet(context(goblin(), 15.0)).health();
        assertThat(health.hpPerSecond().value()).isEqualTo(goblin().hpPerSecond());
        assertThat(health.secondsUntilWhole()).isNull();
    }

    @Test
    void theExperienceLeftIsWhatReachesTheNextLevel() {
        CreatureSheet.Level level = sheet(context(goblin(), 15.0)).level();
        assertThat(level.level()).isEqualTo(2);
        assertThat(new Progression(2.31).advance(level.left().value())).isEqualTo(3.0);
        assertThat(new Progression(2.31).advance(0.999 * level.left().value())).isLessThan(3.0);
    }

    @Test
    void atTheHighestLevelThereIsNoNext() {
        Entity highest = goblin().withAttributes(goblin().attributes().withLevel(64.0));
        CreatureSheet.Level level = sheet(context(highest, 15.0)).level();
        assertThat(level).isEqualTo(new CreatureSheet.Level(64, null, null));
    }

    @Test
    void oneWithNoAttributesOrHpHasASheetToo() {
        CreatureSheet sheet = sheet(context(TestArea.hermit().withMass(70_000.0), 15.0));
        assertThat(sheet.health()).isNull();
        assertThat(sheet.level()).isNull();
        assertThat(sheet.actions()).extracting(CreatureSheet.ActionSheet::action)
                .containsExactly("step", "wait", "throw");
        assertThat(sheet.defence().evasion().value()).isPositive();
    }
}
