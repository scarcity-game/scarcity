package com.pessimisticit.scarcity.world.engine;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import com.pessimisticit.scarcity.codex.effect.Effects;
import com.pessimisticit.scarcity.combat.Strike;
import com.pessimisticit.scarcity.world.model.Capacity;
import com.pessimisticit.scarcity.world.model.Controller;
import com.pessimisticit.scarcity.world.model.Creature;
import com.pessimisticit.scarcity.world.model.EffectTemplate;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Equipment;
import com.pessimisticit.scarcity.world.model.Position;
import com.pessimisticit.scarcity.world.model.Prototypes;
import com.pessimisticit.scarcity.world.model.Uses;
import com.pessimisticit.scarcity.world.model.character.Characters;
import java.util.ArrayList;
import java.util.List;
import java.util.SplittableRandom;
import java.util.stream.DoubleStream;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;

/** What uses effects up, ends them and keeps them going (docs/creatures.md, "Timed effects"), by the real rules. */
class EffectUsesTest {

    private static final String HERO = "entity:00000000-0000-4000-8000-000000000011";
    /** Before the hero's, so it is the foe's turn first. */
    private static final String STRIKER = "entity:00000000-0000-4000-8000-000000000001";
    private static final Controller USER = new Controller.User("00000000-0000-4000-8000-0000000000ff");
    private static final Controller FOE = new Controller.Service("foe");
    private static final double START = 10.0;
    private static final double HIT = 9.0;
    private static final double MISS = -9.0;
    /** Damage drawn at its mean. */
    private static final double MEAN = 0.0;

    private static Creature hero() {
        Characters characters = Characters.standard();
        Creature made = (Creature) characters.make(characters.defaultChoice(), "hero", new SplittableRandom(7)).player()
                .withPosition(new Position(5.0, 4.0)).withController(USER);
        return ((Creature) new Equipment(made, List.of()).refreshed(0.0)).withBloodColor(null);
    }

    private static Creature with(Creature on, EffectTemplate effect, double time) {
        return on.withEffect(effect.on(on.maxHp(), time), time);
    }

    private static Creature hero(EffectTemplate effect) {
        return with(hero(), effect, START);
    }

    /** A goblin {@code place} of the way round the hero, within its reach. */
    private static Creature goblin(double place) {
        double angle = 2 * Math.PI * place;
        Creature goblin = (Creature) Prototypes.standard().get("goblin").withRadius(0.15).withController(null)
                .withPosition(new Position(5.0 + 0.6 * Math.cos(angle), 4.0 + 0.6 * Math.sin(angle)));
        return goblin.withBloodColor(null).withBody(null);
    }

    /** These draws, and a side of the mode for each of a damage. */
    private static ScriptedRandom drawing(double... draws) {
        ScriptedRandom random = new ScriptedRandom().normal(draws);
        DoubleStream.of(draws).filter(draw -> draw == MEAN).forEach(_ -> random.uniform(0.9));
        return random;
    }

    /** {@code hero} after a goblin strikes at it at {@code time}, with these draws and no others. */
    private static Creature struck(Creature hero, double time, double... draws) {
        return (Creature) struckIn(hero, time, draws).state(HERO);
    }

    private static Store struckIn(Creature hero, double time, double... draws) {
        Store store = Room.walled(time).put(HERO, hero).put(STRIKER, goblin(0.0).withController(FOE));
        ScriptedRandom random = drawing(draws);
        log = store.advance(Intent.of(STRIKER, Strike.specFor(HERO), FOE), random).log();
        assertThat(random.exhausted()).as("every scripted draw is drawn").isTrue();
        return store;
    }

    /** The last advance's log. */
    private static List<LogEntry> log = List.of();

    private static JsonNode result(String effect) {
        return log.stream().filter(EffectEntry.class::isInstance).map(EffectEntry.class::cast)
                .filter(entry -> effect.equals(entry.loggedEffect().type())).findFirst().orElseThrow().result();
    }

    private static String foe(int place) {
        return "entity:00000000-0000-4000-8000-0000000001%02d".formatted(place);
    }

    /** The room after {@code hero} strikes the first of {@code foes}, all around it, with these draws and no others. */
    private static Store strikes(Creature hero, List<? extends Entity> foes, double... draws) {
        Store store = Room.walled(START).put(HERO, hero);
        IntStream.range(0, foes.size()).forEach(place -> store.put(foe(place), foes.get(place)));
        ScriptedRandom random = drawing(draws);
        log = store.advance(Intent.of(HERO, Strike.specFor(foe(0)), USER), random).log();
        assertThat(random.exhausted()).as("every scripted draw is drawn").isTrue();
        return store;
    }

    private static List<Creature> goblins(int count) {
        return IntStream.range(0, count).mapToObj(place -> goblin((double) place / count)).toList();
    }

    private static double left(Store store, Uses.Use use) {
        return store.state(HERO).left(use, START);
    }

    @Test
    void aDodgeIsSpentOnlyOnABlowThatWouldHitAndTheLastEndsIt() {
        Creature two = hero(Effects.DODGING.at(2));
        Creature missed = struck(two, START, MISS);
        assertThat(missed.left(Uses.Use.DODGE, START)).as("a miss needs no dodge").isEqualTo(2.0);
        Creature one = struck(missed, START + 1, HIT);
        assertThat(result("melee-attack").path("hit").asBoolean()).isFalse();
        assertThat(result("melee-attack").path("dodged").asBoolean()).isTrue();
        assertThat(one.hp()).isEqualTo(one.maxHp());
        assertThat(one.left(Uses.Use.DODGE, START + 1)).isEqualTo(1.0);
        Creature none = struck(one, START + 2, HIT);
        assertThat(none.timedEffects(START + 2)).isEmpty();
        Creature hurt = struck(none, START + 3, HIT, MEAN);
        assertThat(hurt.hp()).isLessThan(hurt.maxHp());
        assertThat(result("melee-attack").has("dodged")).isFalse();
    }

    @Test
    void theMostTimeEndsAnEffectWithUsesLeft() {
        Creature dodging = hero(Effects.DODGING.at(10));
        assertThat(struck(dodging, START + 89.9, HIT).hp()).isEqualTo(dodging.maxHp());
        assertThat(struck(dodging, START + 90, HIT, MEAN).hp()).isLessThan(dodging.maxHp());
        assertThat(hero(Effects.ACCURACY.at(5)).changed(Capacity.ACCURACY, 1.0, START + 90)).isEqualTo(1.0);
        assertThat(hero(Effects.STONE_SHELL.at(10)).left(Uses.Use.ABSORB, START + 60)).isZero();
        assertThat(hero(Effects.CLEAVING.at(3)).left(Uses.Use.CLEAVE, START + 60)).isZero();
    }

    @Test
    void accuracyGoesOnForItsLeastTimeOnceItsAttacksHaveLanded() {
        Creature aiming = hero(Effects.ACCURACY.at(1));
        assertThat(left(strikes(aiming, goblins(1), MISS), Uses.Use.LAND)).as("a miss doesn't count").isEqualTo(1.0);
        Creature after = (Creature) strikes(aiming, goblins(1), HIT, MEAN).state(HERO);
        assertThat(after.left(Uses.Use.LAND, START)).isZero();
        assertThat(after.changed(Capacity.ACCURACY, 1.0, START + 19.9)).isEqualTo(2.0);
        assertThat(after.changed(Capacity.ACCURACY, 1.0, START + 20)).isEqualTo(1.0);
        Creature late = struckLate(aiming);
        assertThat(late.timedEffects(START + 30)).as("used up after its least time: over at once").isEmpty();
    }

    /** {@code hero} after it lands a strike 30 s in. */
    private static Creature struckLate(Creature hero) {
        Store store = Room.walled(START + 30).put(HERO, hero).put(foe(0), goblin(0.0));
        store.advance(Intent.of(HERO, Strike.specFor(foe(0)), USER), drawing(HIT, MEAN));
        return (Creature) store.state(HERO);
    }

    @Test
    void aCleaveAgainstOneIsAnOrdinaryBlowAndSpendsNothing() {
        Store store = strikes(hero(Effects.CLEAVING.at(3)), goblins(1), HIT, MEAN);
        assertThat(hurt(store, 1)).containsExactly(0);
        assertThat(left(store, Uses.Use.CLEAVE)).isEqualTo(3.0);
    }

    @Test
    void anyHitOfACleaveHitsAllInReachAndSpendsOne() {
        Store store = strikes(hero(Effects.CLEAVING.at(3)), goblins(3), MISS, MISS, HIT, MEAN, MEAN, MEAN);
        assertThat(hurt(store, 3)).containsExactly(0, 1, 2);
        assertThat(left(store, Uses.Use.CLEAVE)).isEqualTo(2.0);
        assertThat(result("cleave").path("struck")).extracting(each -> each.path("onTarget").asBoolean())
                .containsExactly(false, false, true);

        store = strikes(hero(Effects.CLEAVING.at(3)), goblins(3), MISS, MISS, MISS);
        assertThat(hurt(store, 3)).isEmpty();
        assertThat(left(store, Uses.Use.CLEAVE)).isEqualTo(3.0);

        store = strikes(hero(Effects.CLEAVING.at(1)), goblins(3), HIT, MISS, MISS, MEAN, MEAN, MEAN);
        assertThat(store.state(HERO).timedEffects(START)).as("the last").isEmpty();
    }

    @Test
    void aCleaveGoesOnPastOneThatDiesAndLeavesTheNeutralAndTheFarAlone() {
        List<Creature> foes = new ArrayList<>(goblins(8));
        foes.set(0, (Creature) foes.getFirst().withHp(0.01));
        foes.set(3, (Creature) foes.get(3).withFaction(null));
        foes.set(5, (Creature) foes.get(5).withPosition(new Position(8.0, 4.0)));
        double[] draws = {HIT, MISS, MISS, MISS, MISS, MISS, MEAN, MEAN, MEAN, MEAN, MEAN, MEAN};
        Store store = strikes(hero(Effects.CLEAVING.at(3)), foes, draws);
        assertThat(store.entities()).as("dead").doesNotContainKey(foe(0));
        assertThat(IntStream.range(1, 8).filter(place -> wounded(store, place)).boxed().toList())
                .containsExactly(1, 2, 4, 6, 7);
        assertThat(store.state(foe(3)).foes()).as("no blow was struck at it").isEmpty();
    }

    private static List<Integer> hurt(Store store, int count) {
        return IntStream.range(0, count).filter(place -> wounded(store, place)).boxed().toList();
    }

    private static boolean wounded(Store store, int place) {
        return store.state(foe(place)).hp() < goblin(0.0).hp();
    }

    @Test
    void aShellTakesWhatGetsThroughTheArmourAndBreaksWithinABlow() {
        Creature bare = struck(hero(), START, HIT, MEAN);
        double blow = bare.maxHp() - bare.hp();
        Creature shelled = struck(hero(Effects.STONE_SHELL.at(10)), START, HIT, MEAN);
        assertThat(shelled.hp()).isEqualTo(shelled.maxHp());
        assertThat(shelled.healing()).as("no hp was lost, so none is regained").isNull();
        assertThat(shelled.left(Uses.Use.ABSORB, START)).isCloseTo(1.2 * shelled.maxHp() - blow, within(1e-9));
        assertThat(result("damage").path("absorbed").asDouble()).isCloseTo(blow, within(1e-9));

        Creature thin = hero(Effects.STONE_SHELL.at(10))
                .spent(Uses.Use.ABSORB, 1.2 * hero().maxHp() - 0.25 * blow, START);
        Creature broken = struck(thin, START, HIT, MEAN);
        assertThat(broken.maxHp() - broken.hp()).isCloseTo(0.75 * blow, within(1e-9));
        assertThat(result("damage").path("absorbed").asDouble()).isCloseTo(0.25 * blow, within(1e-9));
        assertThat(broken.timedEffects(START)).isEmpty();
    }

    @Test
    void aRageLastsHalfAMinuteFromTheLastBlowButNoLongerThanItsMost() {
        Creature raging = hero(Effects.BERSERK_RAGE);
        assertThat(raging.attributes().strength() * 2).isEqualTo(raging.affected(START).attributes().strength());
        assertThat(raging.timedEffects(START + 30)).as("no blow").isEmpty();
        Creature on = struck(raging, START + 25, MISS);
        assertThat(on.changed(Capacity.SPEED, 1.0, START + 54.9)).as("a miss is a fight too").isEqualTo(2.5);
        assertThat(on.timedEffects(START + 55)).isEmpty();
        Creature longer = struck(struck(on, START + 50, MISS), START + 75, MISS);
        assertThat(longer.timedEffects(START + 89.9)).hasSize(1);
        assertThat(longer.timedEffects(START + 90)).isEmpty();
        Creature striking = (Creature) strikes(raging, goblins(1), MISS).state(HERO);
        assertThat(striking.timedEffects(START + 29.9)).hasSize(1);
    }

    @Test
    void hasteAndRageTogetherAreNoQuickerThanEither() {
        Creature both = with(hero(Effects.BERSERK_RAGE), Effects.HASTE, START);
        assertThat(both.changed(Capacity.SPEED, 1.0, START)).isEqualTo(2.5);
        assertThat(both.changed(Capacity.SPEED, 1.0, START + 35)).as("the haste is left").isEqualTo(2.5);
    }

    @Test
    void regenerationAddsToItsOwnAndEndsOnceItIsWholeButNotBeforeItsLeastTime() {
        Creature hurt = hero().struck(1.0, START);
        double own = 5 * hurt.hpPerSecond();
        Creature mending = with(hurt, Effects.REGENERATION.at(1), START);
        assertThat(mending.asOf(START + 5).hp()).isCloseTo(1.0 + own + 5.0, within(1e-9));
        assertThat(mending.secondsUntilWhole().orElseThrow()).isLessThan(mending.maxHp());

        Creature again = ((Creature) mending.asOf(START + 20)).struck(1.0, START + 20);
        assertThat(again.asOf(START + 25).hp()).as("whole before 30 s, it still works").isGreaterThan(6.0);
        assertThat(((Creature) again.asOf(START + 29)).timedEffects(START + 29)).hasSize(1);
        assertThat(((Creature) again.asOf(START + 31)).timedEffects(START + 31)).as("whole and past 30 s").isEmpty();

        Creature late = ((Creature) mending.asOf(START + 29)).struck(1.0, START + 29);
        assertThat(((Creature) late.asOf(START + 35)).timedEffects(START + 35)).as("not whole yet").hasSize(1);
        assertThat(((Creature) late.asOf(START + 45)).timedEffects(START + 45)).isEmpty();
    }

    @Test
    void theSameAgainAddsItsUsesAndBeginsItsTimeAnew() {
        Creature dodging = with(hero(Effects.DODGING.at(10)).spent(Uses.Use.DODGE, 4.0, START),
                Effects.DODGING.at(10), START + 50);
        assertThat(dodging.timedEffects(START + 50)).hasSize(1);
        assertThat(dodging.left(Uses.Use.DODGE, START + 139)).isEqualTo(16.0);
        assertThat(dodging.left(Uses.Use.DODGE, START + 140)).isZero();
        Creature shelled = with(hero(Effects.STONE_SHELL.at(10)), Effects.STONE_SHELL.at(5), START);
        assertThat(shelled.left(Uses.Use.ABSORB, START)).isCloseTo(1.8 * shelled.maxHp(), within(1e-9));
        Creature hasty = with(hero(Effects.HASTE), Effects.HASTE, START + 10);
        assertThat(hasty.changed(Capacity.SPEED, 1.0, START + 49)).as("no quicker").isEqualTo(2.5);
        assertThat(hasty.timedEffects(START + 50)).isEmpty();
        Creature mending = with(hero(Effects.REGENERATION.at(1)), Effects.REGENERATION.at(1), START);
        assertThat(mending.changed(Capacity.MENDING, 0.0, START)).isEqualTo(1.0);
    }
}
