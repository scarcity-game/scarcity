package com.pessimisticit.scarcity.world.engine;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;

import com.pessimisticit.scarcity.combat.Combat;
import com.pessimisticit.scarcity.combat.CreatureSheet;
import com.pessimisticit.scarcity.combat.Strike;
import com.pessimisticit.scarcity.world.model.ActionSpec;
import com.pessimisticit.scarcity.world.model.Capacity;
import com.pessimisticit.scarcity.world.model.Controller;
import com.pessimisticit.scarcity.world.model.Creature;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Equipment;
import com.pessimisticit.scarcity.world.model.Item;
import com.pessimisticit.scarcity.world.model.ItemPrototypes;
import com.pessimisticit.scarcity.world.model.Player;
import com.pessimisticit.scarcity.world.model.Position;
import com.pessimisticit.scarcity.world.model.Prototypes;
import com.pessimisticit.scarcity.world.model.Stairs;
import com.pessimisticit.scarcity.world.model.TimedEffect;
import com.pessimisticit.scarcity.world.model.WorldJson;
import com.pessimisticit.scarcity.world.model.character.Characters;
import com.pessimisticit.scarcity.world.model.rules.AreaView;
import com.pessimisticit.scarcity.world.model.rules.Arrive;
import com.pessimisticit.scarcity.world.model.rules.Departure;
import com.pessimisticit.scarcity.world.model.rules.DrinkAction;
import java.util.List;
import java.util.Map;
import java.util.SplittableRandom;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

/** Potions drunk by the game's character through the real rules and engine (docs/items.md, "Potions"). */
class PotionsTest {

    private static final String HERO = "entity:00000000-0000-4000-8000-000000000011";
    private static final String DUMMY = "entity:00000000-0000-4000-8000-000000000012";
    private static final String POTION = "item:00000000-0000-4000-8000-000000000021";
    private static final String STAIRS = "entity:00000000-0000-4000-8000-0000000000a1";
    private static final Controller USER = new Controller.User("00000000-0000-4000-8000-0000000000ff");
    private static final double START = 10.0;

    /** A level 1 character with nothing on, as one stored before potions: it has no key and no action of theirs. */
    private static Creature hero() {
        Characters characters = Characters.standard();
        Player made = characters.make(characters.defaultChoice(), "hero", new SplittableRandom(7)).player();
        return (Creature) new Equipment(made, List.of()).refreshed()
                .withPosition(new Position(1.0, 4.0)).withSpeed(1.0).withController(USER);
    }

    /** The hero in the walled room (10 by 8 m) at {@link #START}, with {@code count} of a potion. */
    private static Store store(Entity hero, String potion, int count) {
        return Room.walled(START).put(HERO, hero).putItem(HERO, POTION, potions(potion, count));
    }

    private static Item potions(String potion, int count) {
        Item stack = ItemPrototypes.get(potion);
        for (int more = 1; more < count; more++) {
            stack = stack.combine(ItemPrototypes.get(potion));
        }
        return stack;
    }

    private static AdvanceResult act(Store store, ActionSpec spec) {
        return store.advance(Intent.of(HERO, spec, USER), new ScriptedRandom());
    }

    private static Creature hero(Store store) {
        return (Creature) store.state(HERO);
    }

    private static Creature drunk(Entity hero, String potion) {
        Store store = store(hero, potion, 1);
        act(store, DrinkAction.specFor(POTION));
        return hero(store);
    }

    private static CreatureSheet sheet(Store store) {
        AreaSnapshot snapshot = store.snapshot();
        return CreatureSheet.of(AreaView.of(Room.AREA, snapshot.area(), store.entities()), HERO, Combat.standard());
    }

    private static Stream<String> lasting() {
        return ItemPrototypes.all().keySet().stream().filter(name -> name.startsWith("potion-"))
                .filter(name -> !drunk(hero(), name).timedEffects(START + 1).isEmpty());
    }

    @Test
    void healingGivesBackThreeQuartersOfMaxHpAtOnceAndNeverMore() {
        Creature hurt = hero().struck(1.0, START);
        double maxHp = hurt.maxHp();
        assertThat(drunk(hurt, "potion-of-healing").hp()).isBetween(1.0 + 0.75 * maxHp, 1.01 + 0.75 * maxHp);
        assertThat(drunk(hero().struck(0.5 * maxHp, START), "potion-of-healing").hp()).isEqualTo(maxHp);
    }

    @Test
    void lifeRaisesMaxHpForGoodAndHpKeepsItsShare() {
        Creature half = (Creature) hero().struck(0.5 * hero().maxHp(), START);
        Creature after = drunk(half, "potion-of-life");
        assertThat(after.maxHp()).isCloseTo(1.15 * half.maxHp(), within(1e-12));
        assertThat(after.hp() / after.maxHp()).isBetween(0.5, 0.501);
    }

    @Test
    void strengthRisesForGood() {
        assertThat(drunk(hero(), "potion-of-strength").attributes().strength())
                .isEqualTo(hero().attributes().strength() + 0.5);
    }

    @Test
    void experienceIsHalfALevelAndLevelsUpWhenItCrossesOne() {
        assertThat(drunk(hero(), "potion-of-experience").attributes().level()).isEqualTo(1.5);
        Entity nearly = hero().withAttributes(hero().attributes().withLevel(1.75));
        Creature after = drunk(nearly, "potion-of-experience");
        assertThat(after.attributes().level()).isGreaterThan(2.0).isLessThan(2.25);
        assertThat(after.skillPoints()).isEqualTo(2);
        assertThat(after.maxHp()).isGreaterThan(nearly.maxHp());
    }

    @ParameterizedTest
    @MethodSource("lasting")
    void aLastingPotionWorksAndEndsWithNothingRemovingIt(String potion) {
        Store store = store(hero(), potion, 1);
        CreatureSheet before = sheet(store);
        act(store, DrinkAction.specFor(POTION));
        TimedEffect effect = hero(store).timedEffects(START + 1).getFirst();
        effect.changes().keySet().forEach(capacity -> assertThat(hero(store).changed(capacity, 2.0, START + 1))
                .as("%s of %s", capacity, potion).isNotEqualTo(2.0));
        assertThat(sheet(store).toString()).contains("timed-effect");

        // The key is still there when the area's time has passed it: nothing took it away.
        Entity stored = hero(store);
        Store later = Room.walled(effect.until()).put(HERO, stored);
        assertThat(WorldJson.toJson(stored)).contains("timedEffects");
        CreatureSheet after = sheet(later);
        assertThat(after.defence()).isEqualTo(before.defence());
        assertThat(after.actions()).isEqualTo(before.actions());
        assertThat(after.senses()).isEqualTo(before.senses());
        assertThat(after.health().fullHpPerSecond()).isEqualTo(before.health().fullHpPerSecond());
    }

    @Test
    void aStepSlowsDownWhereHasteEndsAndMeetsTheWallWhenItShould() {
        // Haste until 11: from x 1 at 1.5 m/s for a second to 2.5, then at 1 m/s.
        Entity hasty = hero().withTimedEffect(new TimedEffect("haste", START + 1, Map.of(Capacity.SPEED, 1.5)));
        Store clear = Room.walled(START).put(HERO, hasty);
        act(clear, Room.stepTo(5.0, 4.0));
        assertThat(clear.area().time()).isCloseTo(START + 1 + 2.5, within(1e-9));
        assertThat(clear.state(HERO).position()).isEqualTo(new Position(5.0, 4.0));

        double radius = hasty.radius();
        Store wall = Room.walled(START).put(HERO, hasty.withPosition(new Position(6.0, 4.0)));
        act(wall, Room.stepTo(10.5, 4.0));
        assertThat(wall.state(HERO).position().x()).isCloseTo(10.0 - radius, within(1e-6));
        assertThat(wall.area().time()).as("1.5 m in the first second, the rest at 1 m/s")
                .isCloseTo(START + 1 + (10.0 - radius - 7.5), within(1e-6));
    }

    @Test
    void aBlowBegunInHasteIsQuickerAndTheNextOneAfterItIsNot() {
        Entity dummy = Prototypes.get("goblin").withPosition(new Position(1.6, 4.0)).withDamageable(false).withController(null);
        double usual = strikes(hero(), dummy);
        Entity hasty = hero().withTimedEffect(new TimedEffect("haste", START + 0.01, Map.of(Capacity.ATTACK_SPEED, 1.5)));
        Store store = Room.walled(START).put(HERO, hasty).put(DUMMY, dummy);
        act(store, Strike.specFor(DUMMY));
        assertThat(store.area().time() - START).as("fixed when it began").isCloseTo(usual / 1.5, within(1e-9));
        double from = store.area().time();
        act(store, Strike.specFor(DUMMY));
        assertThat(store.area().time() - from).isCloseTo(usual, within(1e-9));
    }

    private static double strikes(Entity hero, Entity dummy) {
        Store store = Room.walled(START).put(HERO, hero).put(DUMMY, dummy);
        act(store, Strike.specFor(DUMMY));
        return store.area().time() - START;
    }

    @Test
    void regenerationThatEndsDuringAWaitIsCountedUpToItsEnd() {
        Creature hurt = hero().struck(1.0, START);
        Creature helped = hurt.withTimedEffect(new TimedEffect("regeneration", START + 10, Map.of(Capacity.REGENERATION, 4.0)));
        Store store = Room.walled(START).put(HERO, helped);
        act(store, Room.waitFor(30.0));
        double rate = hurt.hpPerSecond();
        assertThat(hero(store).hp()).isCloseTo(1.0 + rate * (hurt.healing().seconds(START + 30)
                + 3 * hurt.healing().seconds(START + 10)), within(1e-9));
        assertThat(WorldJson.toJson(hero(store))).as("the end of the wait tidied it up").doesNotContain("timedEffects");
    }

    @Test
    void theSameAgainLastsLongerAndIsNoStronger() {
        Store store = store(hero(), "potion-of-haste", 2);
        act(store, DrinkAction.specFor(POTION));
        double until = hero(store).timedEffects(START).getFirst().until();
        act(store, DrinkAction.specFor(POTION));
        List<TimedEffect> effects = hero(store).timedEffects(START);
        assertThat(effects).hasSize(1);
        assertThat(effects.getFirst().until()).isEqualTo(until + 40.0);
        assertThat(hero(store).changed(Capacity.SPEED, 1.0, START + 5)).isEqualTo(1.5);
    }

    @Test
    void differentEffectsOnOneNumberBothWork() {
        Store store = store(hero(), "potion-of-haste", 1);
        String rage = "item:00000000-0000-4000-8000-000000000022";
        store.putItem(HERO, rage, ItemPrototypes.get("potion-of-berserk-rage"));
        act(store, DrinkAction.specFor(POTION));
        act(store, DrinkAction.specFor(rage));
        assertThat(hero(store).changed(Capacity.SPEED, 1.0, START + 5)).isCloseTo(1.5 * 1.4, within(1e-12));
        assertThat(hero(store).changed(Capacity.SPEED, 1.0, START + 30)).as("the rage is over").isEqualTo(1.5);
    }

    @Test
    void drinkingTakesOneOfAStackTheLastIsGoneAndWithoutOneThereIsNoDrinking() {
        Store store = store(hero(), "potion-of-might", 2);
        AdvanceResult first = act(store, DrinkAction.specFor(POTION));
        assertThat(store.items().get(POTION).count()).isEqualTo(1.0);
        assertThat(store.area().time()).isEqualTo(START + DrinkAction.DURATION);
        assertThat(first.log()).filteredOn(EffectEntry.class::isInstance).map(EffectEntry.class::cast)
                .extracting(entry -> entry.loggedEffect().type()).as("no noise").containsExactly("drink", "affect");
        act(store, DrinkAction.specFor(POTION));
        assertThat(store.items()).isEmpty();
        assertThatThrownBy(() -> act(store, DrinkAction.specFor(POTION))).isInstanceOf(IntentRejected.class)
                .hasMessageContaining("not in the entity's actions");
    }

    @Test
    void onlyAPotionItCarriesCanBeDrunk() {
        String other = "item:00000000-0000-4000-8000-000000000022";
        Store store = store(hero(), "potion-of-might", 1).put(DUMMY, Prototypes.get("goblin").withPosition(new Position(5.0, 4.0)))
                .putItem(DUMMY, other, ItemPrototypes.get("potion-of-might"));
        assertThatThrownBy(() -> act(store, DrinkAction.specFor(other))).isInstanceOf(IntentRejected.class)
                .hasMessageContaining("not carried");
        String dagger = "item:00000000-0000-4000-8000-000000000023";
        store.putItem(HERO, dagger, ItemPrototypes.get("dagger"));
        assertThatThrownBy(() -> act(store, DrinkAction.specFor(dagger))).isInstanceOf(IntentRejected.class)
                .hasMessageContaining("no potion");
    }

    @Test
    void aStoredPotionReadsBackWithoutKeepingWhatItDoes() {
        Item potion = potions("potion-of-haste", 3);
        assertThat(WorldJson.toJson(potion)).contains("\"draught\"", "\"effect\":\"affect\"", "\"attack-speed\":1.5");
        assertThat(WorldJson.fromJson(WorldJson.toJson(potion), Item.class)).isEqualTo(potion);
        Creature affected = hero().withTimedEffect(new TimedEffect("haste", 12.5, Map.of(Capacity.SPEED, 1.5)));
        assertThat(WorldJson.fromJson(WorldJson.toJson(affected), Entity.class)).isEqualTo(affected);
    }

    @Test
    void byTheStairsAnEffectKeepsItsTimeLeftWhateverTheClockThere() {
        Creature hurt = hero().struck(1.0, START).withTimedEffect(
                new TimedEffect("regeneration", START + 21, Map.of(Capacity.REGENERATION, 4.0)));
        Store above = Room.walled(START).put(HERO, hurt.withPosition(new Position(4.0, 4.0)))
                .put(STAIRS, Stairs.down("stairs").withPosition(new Position(4.0, 4.0)));
        Departure left = act(above, new ActionSpec("traverse", Room.object("{\"stairs\":\"" + STAIRS + "\"}")))
                .departures().getFirst();
        assertThat(left.time()).isEqualTo(START + 1);

        double arrival = 503.0;
        Entity placeholder = Arrive.placeholder(left.arriving(arrival), left.items(), new Position(5.0, 4.0), 3.0);
        Store below = Room.walled(500.0).put("entity:00000000-0000-4000-8000-0000000000b1", placeholder);
        below.warmUp(arrival, new ScriptedRandom());
        assertThat(hero(below).timedEffects(arrival).getFirst().until()).isEqualTo(arrival + 20);
        assertThat(hero(below).asOf(arrival + 30).hp()).as("the crossing itself heals nothing")
                .isCloseTo(((Creature) left.entity()).asOf(left.time() + 30).hp(), within(1e-9));
    }
}
