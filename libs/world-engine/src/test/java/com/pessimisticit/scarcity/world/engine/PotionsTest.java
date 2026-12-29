package com.pessimisticit.scarcity.world.engine;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;

import com.pessimisticit.scarcity.codex.effect.Effects;
import com.pessimisticit.scarcity.combat.Combat;
import com.pessimisticit.scarcity.combat.CreatureSheet;
import com.pessimisticit.scarcity.combat.Strike;
import com.pessimisticit.scarcity.world.model.ActionSpec;
import com.pessimisticit.scarcity.world.model.Capacity;
import com.pessimisticit.scarcity.world.model.Controller;
import com.pessimisticit.scarcity.world.model.Creature;
import com.pessimisticit.scarcity.world.model.EffectTemplate;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Equipment;
import com.pessimisticit.scarcity.world.model.Item;
import com.pessimisticit.scarcity.world.model.ItemPrototypes;
import com.pessimisticit.scarcity.world.model.Player;
import com.pessimisticit.scarcity.world.model.Position;
import com.pessimisticit.scarcity.world.model.Prototypes;
import com.pessimisticit.scarcity.world.model.Span;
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
import java.util.function.Function;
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
        return (Creature) new Equipment(made, List.of()).refreshed(0.0)
                .withPosition(new Position(1.0, 4.0)).withSpeed(1.0).withController(USER);
    }

    /** The hero in the walled room (10 by 8 m) at {@link #START}, with {@code count} of a potion. */
    private static Store store(Entity hero, String potion, int count) {
        return Room.walled(START).put(HERO, hero).putItem(HERO, POTION, potions(potion, count));
    }

    private static Item potions(String potion, int count) {
        Item stack = ItemPrototypes.standard().get(potion);
        for (int more = 1; more < count; more++) {
            stack = stack.combine(ItemPrototypes.standard().get(potion));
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
        return ItemPrototypes.standard().all().keySet().stream().filter(name -> name.startsWith("potion-"))
                .filter(name -> !drunk(hero(), name).timedEffects(START + 1).isEmpty());
    }

    @Test
    void healingGivesBackItsHpAtOnceNeverMoreThanAllAndThenALittleEachSecond() {
        Creature hurt = hero().struck(1.0, START);
        double share = 0.2 * 80.0;
        Creature big = ((Creature) hurt.withMaxHp(80.0)).struck(1.0, START);
        assertThat(big.maxHp()).isEqualTo(80.0);
        assertThat(healed(big)).as("20% of 80 is more than 10 hp").isCloseTo(1.0 + share, within(1e-9));
        assertThat(healed((Creature) hurt.withMaxHp(30.0))).as("10 hp is more than 20% of 30")
                .isCloseTo(11.0, within(1e-9));
        Creature small = drunk(hero().struck(5.0, START), "potion-of-healing");
        assertThat(small.hp()).isEqualTo(small.maxHp());

        Store store = store(big, "potion-of-healing", 1);
        act(store, DrinkAction.specFor(POTION));
        act(store, Room.waitFor(39.0));
        double own = 40 * big.hpPerSecond();
        assertThat(hero(store).hp()).as("0.5 hp/s for 30 s beside its own")
                .isCloseTo(1.0 + share + 15.0 + own, within(1e-9));
        assertThat(WorldJson.MODEL.toJson(hero(store))).as("the end of the wait tidied it up")
                .doesNotContain("timedEffects");
    }

    /** Its hp the moment it has drunk a potion of healing. */
    private static double healed(Creature hurt) {
        Store store = store(hurt, "potion-of-healing", 1);
        return act(store, DrinkAction.specFor(POTION)).log().stream().filter(EffectEntry.class::isInstance)
                .map(EffectEntry.class::cast).filter(entry -> "heal".equals(entry.loggedEffect().type()))
                .mapToDouble(entry -> entry.result().path("hpAfter").asDouble()).findFirst().orElseThrow();
    }

    @Test
    void lifeRaisesMaxHpForGoodAndHpKeepsItsShare() {
        Creature half = (Creature) hero().struck(0.5 * hero().maxHp(), START);
        Creature after = drunk(half, "potion-of-life");
        assertThat(after.maxHp()).isCloseTo(1.15 * half.maxHp(), within(1e-12));
        assertThat(after.hp() / after.maxHp()).as("and what it regained in the second it drank")
                .isCloseTo(half.asOf(START + 1).hp() / half.maxHp(), within(1e-9));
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
    void aLastingPotionEndsByItsTimeWithNothingRemovingIt(String potion) {
        CreatureSheet before = sheet(store(hero(), potion, 1));
        Entity stored = drunk(hero(), potion);
        TimedEffect effect = hero(Room.walled(START).put(HERO, stored)).timedEffects(START + 1).getFirst();
        // The key is still there when the area's time has passed it: nothing took it away.
        double end = effect.span().until() == null ? effect.span().least() : effect.span().until();
        Store later = Room.walled(end).put(HERO, stored);
        assertThat(WorldJson.MODEL.toJson(stored)).contains("timedEffects");
        CreatureSheet after = sheet(later);
        assertThat(after.defence()).isEqualTo(before.defence());
        assertThat(after.stats()).isEqualTo(before.stats());
        assertThat(after.actions()).isEqualTo(before.actions());
        assertThat(after.senses()).isEqualTo(before.senses());
        assertThat(after.health()).isEqualTo(before.health());
    }

    @Test
    void aStepSlowsDownWhereHasteEndsAndMeetsTheWallWhenItShould() {
        // Haste until 11: from x 1 at 2.5 m/s for a second to 3.5, then at 1 m/s.
        Entity hasty = hasty(START + 1);
        Store clear = Room.walled(START).put(HERO, hasty);
        act(clear, Room.stepTo(5.0, 4.0));
        assertThat(clear.area().time()).isCloseTo(START + 1 + 1.5, within(1e-9));
        assertThat(clear.state(HERO).position()).isEqualTo(new Position(5.0, 4.0));

        double radius = hasty.radius();
        Store wall = Room.walled(START).put(HERO, hasty.withPosition(new Position(6.0, 4.0)));
        act(wall, Room.stepTo(10.5, 4.0));
        assertThat(wall.state(HERO).position().x()).isCloseTo(10.0 - radius, within(1e-6));
        assertThat(wall.area().time()).as("2.5 m in the first second, the rest at 1 m/s")
                .isCloseTo(START + 1 + (10.0 - radius - 8.5), within(1e-6));
    }

    @Test
    void hasteTakesTwoFifthsOfTheTimeOfAllButWaitingAndIsFixedWhenAnActionBegins() {
        Entity dummy = Prototypes.standard().get("goblin").withPosition(new Position(1.6, 4.0))
                .withDamageable(false).withController(null);
        double usual = strikes(hero(), dummy);
        Store store = Room.walled(START).put(HERO, hasty(START + 0.01)).put(DUMMY, dummy);
        act(store, Strike.specFor(DUMMY));
        assertThat(store.area().time() - START).as("fixed when it began").isCloseTo(0.4 * usual, within(1e-9));
        double from = store.area().time();
        act(store, Strike.specFor(DUMMY));
        assertThat(store.area().time() - from).isCloseTo(usual, within(1e-9));

        Store quick = store(hasty(START + 9), "potion-of-stealth", 1);
        act(quick, DrinkAction.specFor(POTION));
        assertThat(quick.area().time()).as("drinking").isCloseTo(START + 0.4, within(1e-9));
        act(quick, new ActionSpec("yell", Room.object("{}")));
        assertThat(quick.area().time()).as("yelling").isCloseTo(START + 0.44, within(1e-9));
        act(quick, Room.waitFor(2.0));
        assertThat(quick.area().time()).as("waiting").isCloseTo(START + 2.44, within(1e-9));
    }

    private static Creature hasty(double until) {
        return hero().withEffect(new TimedEffect("haste", null, Map.of(Capacity.SPEED, 2.5), null, Span.of(until)),
                START);
    }

    private static double strikes(Entity hero, Entity dummy) {
        Store store = Room.walled(START).put(HERO, hero).put(DUMMY, dummy);
        act(store, Strike.specFor(DUMMY));
        return store.area().time() - START;
    }

    @Test
    void drinkingTakesOneOfAStackTheLastIsGoneAndWithoutOneThereIsNoDrinking() {
        Store store = store(hero(), "potion-of-cleaving", 2);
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
        Store store = store(hero(), "potion-of-cleaving", 1)
                .put(DUMMY, Prototypes.standard().get("goblin").withPosition(new Position(5.0, 4.0)))
                .putItem(DUMMY, other, ItemPrototypes.standard().get("potion-of-cleaving"));
        assertThatThrownBy(() -> act(store, DrinkAction.specFor(other))).isInstanceOf(IntentRejected.class)
                .hasMessageContaining("not carried");
        String dagger = "item:00000000-0000-4000-8000-000000000023";
        store.putItem(HERO, dagger, ItemPrototypes.standard().get("dagger"));
        assertThatThrownBy(() -> act(store, DrinkAction.specFor(dagger))).isInstanceOf(IntentRejected.class)
                .hasMessageContaining("no potion");
    }

    @Test
    void aStoredPotionReadsBackWithoutKeepingWhatItDoes() {
        Item potion = potions("potion-of-haste", 3);
        assertThat(WorldJson.MODEL.toJson(potion)).contains("\"draught\"", "\"effect\":\"affect\"", "\"speed\":2.5");
        assertThat(WorldJson.MODEL.fromJson(WorldJson.MODEL.toJson(potion), Item.class)).isEqualTo(potion);
        for (String kind : lasting().toList()) {
            Creature affected = drunk(hero(), kind);
            assertThat(WorldJson.MODEL.fromJson(WorldJson.MODEL.toJson(affected), Entity.class)).as(kind)
                    .isEqualTo(affected);
        }
    }

    @Test
    void byTheStairsEffectsKeepTheTimeAndTheUsesTheyHaveLeftWhateverTheClockThere() {
        Creature hurt = hero().struck(1.0, START);
        for (EffectTemplate effect : List.of(Effects.AFTER_HEALING, Effects.DODGING.at(7), Effects.STONE_SHELL.at(5),
                Effects.BERSERK_RAGE, Effects.REGENERATION.at(1))) {
            hurt = hurt.withEffect(effect.on(hurt.maxHp(), START), START);
        }
        Store above = Room.walled(START).put(HERO, hurt.withPosition(new Position(4.0, 4.0)))
                .put(STAIRS, Stairs.down("stairs").withPosition(new Position(4.0, 4.0)));
        Departure left = act(above, new ActionSpec("traverse", Room.object("{\"stairs\":\"" + STAIRS + "\"}")))
                .departures().getFirst();
        double took = left.time() - START;
        assertThat(took).as("quicker in a rage").isCloseTo(0.4, within(1e-9));

        double arrival = 503.0;
        Entity placeholder = new Arrive.Params(3.0).placeholder(left.arriving(arrival), left.items(),
                new Position(5.0, 4.0));
        Store below = Room.walled(500.0).put("entity:00000000-0000-4000-8000-0000000000b1", placeholder);
        below.warmUp(arrival, new ScriptedRandom());
        Creature there = hero(below);
        Creature here = (Creature) left.entity();
        assertThat(there.timedEffects(arrival)).extracting(effect -> effect.uses() == null ? 0.0 : effect.uses().left())
                .containsExactlyElementsOf(here.timedEffects(left.time()).stream()
                        .map(effect -> effect.uses() == null ? 0.0 : effect.uses().left()).toList());
        for (TimedEffect effect : there.timedEffects(arrival)) {
            TimedEffect before = here.timedEffects(left.time()).stream()
                    .filter(each -> each.name().equals(effect.name())).findFirst().orElseThrow();
            for (Function<Span, Double> time : List.<Function<Span, Double>>of(Span::until, Span::least, Span::most)) {
                if (time.apply(before.span()) != null) {
                    assertThat(time.apply(effect.span()) - arrival).as(effect.name())
                            .isCloseTo(time.apply(before.span()) - left.time(), within(1e-9));
                }
            }
        }
        assertThat(there.asOf(arrival + 5).hp()).as("the crossing itself heals nothing")
                .isCloseTo(here.asOf(left.time() + 5).hp(), within(1e-9));
    }
}
