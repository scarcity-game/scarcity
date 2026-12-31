package com.pessimisticit.scarcity.predator;

import static com.pessimisticit.scarcity.predator.Den.HERO;
import static com.pessimisticit.scarcity.predator.Den.MATE;
import static com.pessimisticit.scarcity.predator.Den.SELF;
import static com.pessimisticit.scarcity.predator.Den.beast;
import static com.pessimisticit.scarcity.predator.Den.hero;
import static com.pessimisticit.scarcity.predator.Den.hunter;
import static com.pessimisticit.scarcity.predator.Den.mind;
import static com.pessimisticit.scarcity.predator.Den.to;
import static com.pessimisticit.scarcity.predator.Den.turn;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import com.pessimisticit.scarcity.combat.Arms;
import com.pessimisticit.scarcity.combat.Reach;
import com.pessimisticit.scarcity.combat.Strike;
import com.pessimisticit.scarcity.controller.Choice.Plan;
import com.pessimisticit.scarcity.controller.Choice.Situation;
import com.pessimisticit.scarcity.predator.Den.Hunter;
import com.pessimisticit.scarcity.world.model.Compass;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Heard;
import com.pessimisticit.scarcity.world.model.Memory;
import com.pessimisticit.scarcity.world.model.Mind;
import com.pessimisticit.scarcity.world.model.Mind.Mode;
import com.pessimisticit.scarcity.world.model.Position;
import com.pessimisticit.scarcity.world.model.Stairs;
import com.pessimisticit.scarcity.world.model.UnseenAttack;
import com.pessimisticit.scarcity.world.model.rules.Noise;
import com.pessimisticit.scarcity.world.model.rules.Sleep;
import com.pessimisticit.scarcity.world.model.rules.Traverse;
import com.pessimisticit.scarcity.world.model.rules.Yell;
import java.util.List;
import java.util.function.IntFunction;
import java.util.stream.LongStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

/** What a beast does in a walled room, turn after turn. */
class HunterTest {

    private static final Position LEFT = new Position(1.5, 1.5);
    private static final Position NEAR = new Position(3.2, 1.5);
    private static final Position RIGHT = new Position(8.5, 1.5);

    /** It has seen a foe just now, so it doesn't yell. */
    private static final Memory ALARMED = Memory.NONE.withMind(new Mind(Mode.HUNT, 0.0, null, null).alarmedAt(0.0));

    private static Memory inMind(Mode mode, double since, Position goal) {
        return new Memory(List.of(), new Mind(mode, since, 0.3, goal));
    }

    private static String type(Plan plan) {
        return plan.actionSpec().type();
    }

    @Test
    void oneInReachIsStruckAndOneFartherIsChased() {
        Entity lynx = beast("lynx", SELF, LEFT, 1.0);
        Plan strike = hunter(1).plan(turn(lynx, 1.0, ALARMED, hero(new Position(2.2, 1.5))));
        assertThat(strike.actionSpec()).isEqualTo(Strike.specFor(HERO));
        Plan chase = hunter(1).plan(turn(lynx, 1.0, ALARMED, hero(NEAR)));
        assertThat(to(chase).x()).isGreaterThan(LEFT.x());
        assertThat(mind(chase).mode()).isIn(Mode.HUNT, Mode.POUNCE);
    }

    @Test
    void oneInReachBehindAWallIsGoneRoundToNotStruckAt() {
        // At the end of the wall across the room (its corner is at 4, 7): the line between them cuts the corner.
        Entity bear = beast("cave-bear", SELF, new Position(3.35, 6.4), 1.0);
        Entity hero = hero(new Position(4.35, 7.3));
        assertThat(new Reach(bear, hero).gap()).isLessThanOrEqualTo(new Arms(bear).reach());
        Situation turn = turn(bear, 1.0, ALARMED, hero);
        assertThat(turn.areaView().entities()).as("it sees the hero's side").containsKey(HERO);
        assertThat(type(hunter(1).plan(turn))).isNotEqualTo("strike");
    }

    @ParameterizedTest
    @ValueSource(strings = {"lynx", "wolf", "cave-spider", "crocodile"})
    void itHuntsDownOneThatWentRoundTheWall(String prototype) {
        Entity beast = beast(prototype, SELF, LEFT, 1.0);
        // It saw the hero at the top of the wall, who has gone on to the other half.
        Situation first = turn(beast, 0.0, Memory.NONE, hero(new Position(3.5, 8.5)));
        assertThat(first.memory().lastSeen()).hasSize(1);
        Hunter hunter = hunter(1);
        Memory memory = Den.after(first, hunter.plan(first));
        Entity hidden = hero(RIGHT);
        for (int i = 1; i <= 400; i++) {
            Situation turn = turn(beast, i, memory, hidden);
            Plan plan = hunter.plan(turn);
            if (type(plan).equals(Strike.NAME)) {
                return;
            }
            memory = Den.after(turn, plan);
            beast = type(plan).equals("step") ? beast.withPosition(Den.stop(turn, to(plan))) : beast;
        }
        throw new AssertionError(prototype + " never reached the hero");
    }

    @Test
    void badlyHurtItGetsOutOfSightRestsAndHuntsAgainOnceHealed() {
        for (long seed = 0; seed < 10; seed++) {
            Hunter hunter = hunter(seed);
            Entity hero = hero(LEFT);
            Entity lynx = beast("lynx", SELF, new Position(2.8, 3.0), 0.1);
            Memory memory = Memory.NONE;
            int turns = 0;
            Plan plan;
            do {
                Situation turn = turn(lynx, turns, memory, hero);
                plan = hunter.plan(turn);
                assertThat(mind(plan).mode()).isEqualTo(Mode.FLEE);
                memory = Den.after(turn, plan);
                lynx = type(plan).equals("step") ? lynx.withPosition(to(plan)) : lynx;
                turns++;
            } while (type(plan).equals("step") && turns < 40);
            assertThat(type(plan)).as("it rests, seed " + seed).isEqualTo("wait");
            Entity hidden = lynx;
            assertThat(turn(hero, turns, Memory.NONE, hidden).areaView().entities())
                    .as("the hero can't see it").doesNotContainKey(SELF);

            Entity half = beast("lynx", SELF, hidden.position(), 0.6);
            assertThat(mind(hunter.plan(turn(half, turns, memory, hero))).mode()).as("not yet").isEqualTo(Mode.FLEE);
            Entity healed = beast("lynx", SELF, hidden.position(), 0.85);
            assertThat(mind(hunter.plan(turn(healed, turns, memory, hero))).mode()).isEqualTo(Mode.HUNT);
        }
    }

    @Test
    void itKeepsRunningToTheSamePlaceWhileItStillHidesIt() {
        Position goal = new Position(5.5, 2.5);
        Plan plan = hunter(1).plan(turn(beast("lynx", SELF, new Position(3.0, 6.0), 0.1), 5.0,
                inMind(Mode.FLEE, 2.0, goal), hero(LEFT)));
        assertThat(mind(plan).goal()).isEqualTo(goal);
        assertThat(mind(plan).since()).isEqualTo(2.0);
        // The hero has come round the wall: the place is in its sight now.
        Plan other = hunter(1).plan(turn(beast("lynx", SELF, new Position(3.0, 8.0), 0.1), 6.0,
                inMind(Mode.FLEE, 2.0, goal), hero(RIGHT)));
        assertThat(mind(other).goal()).isNotEqualTo(goal);
    }

    @Test
    void itFollowsOneThatLeftByTheStairsUnlessItIsBadlyHurt() {
        Entity stairs = Stairs.down("stairs").withTo(MATE, "area:00000000-0000-4000-8000-000000000009")
                .withTaken(new Stairs.Taken(HERO, "player", 0.0)).withPosition(new Position(3.0, 1.5))
                .withId("entity:00000000-0000-4000-8000-0000000000e4").withVersion(1);
        Plan toward = hunter(1).plan(turn(beast("lynx", SELF, new Position(0.5, 1.5), 1.0), 1.0, Memory.NONE, stairs));
        assertThat(to(toward).distanceTo(stairs.position())).isLessThan(2.5);
        Entity there = beast("lynx", SELF, new Position(2.8, 1.5), 1.0);
        Plan down = hunter(1).plan(turn(there, 1.0, Memory.NONE, stairs));
        assertThat(down.actionSpec()).isEqualTo(new Traverse.Params(stairs.id()).spec());
        assertThat(mind(down).mode()).isEqualTo(Mode.HUNT);
        assertThat(type(hunter(1).plan(turn(there, 11.0, Memory.NONE, stairs)))).as("too late")
                .isNotEqualTo("traverse");
        Entity hurt = beast("lynx", SELF, there.position(), 0.1);
        assertThat(type(hunter(1).plan(turn(hurt, 1.0, Memory.NONE, stairs)))).isEqualTo("wait");
    }

    @Test
    void corneredItFights() {
        // In the corner, with the hero upon it: nowhere to hide first, and no step leads away.
        Entity lynx = beast("lynx", SELF, new Position(0.3, 0.3), 0.1);
        Plan plan = hunter(1).plan(turn(lynx, 1.0, ALARMED, hero(new Position(0.75, 0.75))));
        assertThat(plan.actionSpec()).isEqualTo(Strike.specFor(HERO));
        assertThat(mind(plan).mode()).isEqualTo(Mode.FLEE);
    }

    @Test
    void aPackHoldsBackForTheOthersButNotForLong() {
        Entity wolf = beast("wolf", SELF, new Position(1.5, 4.5), 1.0);
        Entity hero = hero(LEFT);
        Entity far = beast("wolf", MATE, new Position(3.0, 8.5), 1.0);
        Hunter hunter = hunter(1);
        Situation first = turn(wolf, 10.0, ALARMED, hero, far);
        Plan held = hunter.plan(first);
        assertThat(type(held)).isEqualTo("wait");
        assertThat(mind(held)).extracting(Mind::mode, Mind::since).containsExactly(Mode.GATHER, 10.0);

        Memory memory = Den.after(first, held);
        Entity near = beast("wolf", MATE, new Position(2.5, 4.5), 1.0);
        assertThat(type(hunter.plan(turn(wolf, 12.0, memory, hero, near)))).as("the pack is there").isEqualTo("step");
        assertThat(type(hunter.plan(turn(wolf, 15.9, memory, hero, far)))).isEqualTo("wait");
        Situation late = turn(wolf, 16.0, memory, hero, far);
        Plan pounce = hunter.plan(late);
        assertThat(type(pounce)).as("out of patience").isEqualTo("step");
        assertThat(mind(hunter.plan(turn(wolf, 17.0, Den.after(late, pounce), hero, far))).mode())
                .as("and it doesn't stop again").isEqualTo(Mode.POUNCE);
    }

    @Test
    void aLoneWolfAHurtOneAndALynxDoNotHoldBack() {
        Position at = new Position(1.5, 4.5);
        Position far = new Position(3.0, 8.5);
        assertThat(type(hunter(1).plan(turn(beast("wolf", SELF, at, 1.0), 1.0, ALARMED, hero(LEFT)))))
                .isEqualTo("step");
        assertThat(type(hunter(1).plan(turn(beast("wolf", SELF, at, 0.9), 1.0, ALARMED, hero(LEFT),
                beast("wolf", MATE, far, 1.0))))).isEqualTo("step");
        assertThat(type(hunter(1).plan(turn(beast("lynx", SELF, at, 1.0), 1.0, ALARMED, hero(LEFT),
                beast("lynx", MATE, far, 1.0))))).isEqualTo("step");
    }

    @Test
    void eachBeastsNerveIsDrawnOnceAndKept() {
        List<Double> nerves = LongStream.range(0, 200).mapToObj(seed -> mind(hunter(seed)
                .plan(turn(beast("wolf", SELF, LEFT, 1.0), 1.0, Memory.NONE))).nerve()).toList();
        assertThat(nerves).doesNotHaveDuplicates().allMatch(nerve -> nerve > 0.0 && nerve < 0.6);
        assertThat(nerves.stream().mapToDouble(Double::doubleValue).average().orElseThrow()).isBetween(0.28, 0.32);
        assertThat(mind(hunter(9)
                .plan(turn(beast("wolf", SELF, LEFT, 1.0), 2.0, inMind(Mode.HUNT, 1.0, null)))).nerve())
                .isEqualTo(0.3);
    }

    @Test
    void aMindWithNoNerveYetIsGivenOne() {
        Memory without = new Memory(List.of(), new Mind(Mode.FLEE, 1.0, null, null));
        Mind mind = mind(hunter(1).plan(turn(beast("wolf", SELF, LEFT, 1.0), 4.0, without)));
        assertThat(mind.mode()).isEqualTo(Mode.HUNT);
        assertThat(mind.nerve()).isPositive();
    }

    @Test
    void itYellsBeforeItGoesForANewFoe() {
        Situation turn = turn(beast("wolf", SELF, LEFT, 1.0), 1.0, ALARMED, hero(NEAR));
        assertThat(type(hunter(1).plan(turn))).isEqualTo("step");
        assertThat(type(hunter(1).plan(turn(turn.entity(), 1.0, Memory.NONE, hero(NEAR))))).isEqualTo("yell");
    }

    @Test
    void itYellsOncePerEncounterAndHoldsItsNerve() {
        Entity lynx = beast("lynx", SELF, LEFT, 1.0);
        Entity beside = hero(new Position(2.2, 1.5));
        Hunter hunter = hunter(1);
        Situation first = turn(lynx, 1.0, Memory.NONE, beside);
        Plan yell = hunter.plan(first);
        assertThat(yell.actionSpec()).isEqualTo(Yell.specFor());
        Memory memory = Den.after(first, yell);
        Plan strike = hunter.plan(turn(lynx, 1.1, memory, beside));
        assertThat(strike.actionSpec()).isEqualTo(Strike.specFor(HERO));
        assertThat(mind(strike)).extracting(Mind::alarmed, Mind::nerve).containsExactly(1.1, mind(yell).nerve());
        assertThat(type(hunter.plan(turn(lynx, 61.2, memory, beside)))).as("long after").isEqualTo("yell");
    }

    @Test
    void oneThatFleesOrHasNoVoiceNeverYells() {
        Plan flight = hunter(1)
                .plan(turn(beast("lynx", SELF, new Position(2.8, 3.0), 0.1), 5.0, Memory.NONE, hero(LEFT)));
        assertThat(type(flight)).isEqualTo("step");
        assertThat(mind(flight).alarmed()).as("it saw a foe all the same").isEqualTo(5.0);
        assertThat(type(hunter(1).plan(turn(beast("cave-spider", SELF, LEFT, 1.0), 5.0, Memory.NONE,
                hero(new Position(1.95, 1.5)))))).isEqualTo("strike");
    }

    @Test
    void itGoesTowardANoiseAndAlongAWallThatIsInTheWay() {
        Memory memory = Memory.NONE.hearing(new Heard(Noise.Kind.FIGHT, 3.0, Compass.WEST, 1.0));
        Entity inTheOpen = beast("lynx", SELF, new Position(3.0, 3.5), 1.0);
        Position west = to(hunter(1).plan(turn(inTheOpen, 2.0, memory)));
        assertThat(west.x()).isCloseTo(1.0, within(1e-9));
        assertThat(west.y()).isCloseTo(3.5, within(1e-9));

        // Against the room's west wall, near its south one: a step at either is refused, so along it to the north.
        Entity atTheWall = beast("lynx", SELF, new Position(0.5, 0.5), 1.0);
        Situation turn = turn(atTheWall, 2.0, memory);
        Position along = to(hunter(1).plan(turn));
        assertThat(atTheWall.position().compassTo(along)).isEqualTo(Compass.NORTH);
        assertThat(turn.clearStep(along)).isTrue();
    }

    @Test
    void itFollowsAnUnseenAttackThoughTheNoiseOfWhatHitItWasRightHere() {
        Memory memory = Memory.NONE.hearing(new Heard(Noise.Kind.FIGHT, 40.0, null, 1.0))
                .hearing(new Heard(Noise.Kind.FIGHT, 30.0, Compass.EAST, 1.0))
                .attacked(new UnseenAttack(Compass.WEST, 1.0));
        Entity lynx = beast("lynx", SELF, new Position(3.0, 3.5), 1.0);
        assertThat(lynx.position().compassTo(to(hunter(1).plan(turn(lynx, 2.0, memory))))).isEqualTo(Compass.WEST);
    }

    @Test
    void oneThatLostItsNerveRunsTheOtherWayFromAnUnseenAttack() {
        Memory memory = Memory.NONE.attacked(new UnseenAttack(Compass.WEST, 1.0));
        Entity lynx = beast("lynx", SELF, new Position(1.5, 3.5), 0.1);
        Plan flight = hunter(1).plan(turn(lynx, 2.0, memory));
        assertThat(lynx.position().compassTo(to(flight))).isEqualTo(Compass.EAST);
        assertThat(mind(flight).mode()).isEqualTo(Mode.FLEE);
        assertThat(type(hunter(1).plan(turn(lynx, 62.0, memory)))).as("long after, it rests").isEqualTo("wait");
    }

    /** Toward where an unseen attack came from, and away from it, however the walls stand. */
    @ParameterizedTest
    @EnumSource(Compass.class)
    void underAnUnseenAttackItNeverTurnsBackToWhereItJustWas(Compass direction) {
        for (double share : List.of(1.0, 0.1)) {
            for (int start = 0; start < 60; start += 4) {
                Position from = new Position(0.7 + 1.43 * (start % 6), 0.7 + 0.93 * (start / 6));
                if (from.x() > 3.5 && from.x() < 5.5 && from.y() < 7.5) {
                    continue;
                }
                assertThat(turnsBack(beast("jackal", SELF, from, share),
                        time -> Memory.NONE.attacked(new UnseenAttack(direction, 1.0))))
                        .as("with " + share + " of its hp from " + from).isZero();
            }
        }
    }

    /** The noise goes on, always from the same direction, as of a fight behind a wall. */
    @ParameterizedTest
    @EnumSource(Compass.class)
    void goingAfterANoiseItNeverTurnsBackToWhereItJustWas(Compass direction) {
        for (String prototype : List.of("jackal", "adder")) {
            for (int start = 0; start < 60; start += 4) {
                Position from = new Position(0.7 + 1.43 * (start % 6), 0.7 + 0.93 * (start / 6));
                if (from.x() > 3.5 && from.x() < 5.5 && from.y() < 7.5) {
                    continue;
                }
                assertThat(turnsBack(beast(prototype, SELF, from, 1.0),
                        time -> Memory.NONE.hearing(new Heard(Noise.Kind.FIGHT, 3.0, direction, time))))
                        .as(prototype + " from " + from).isZero();
            }
        }
    }

    /** In how many of 30 turns {@code beast} steps to where it was the turn before the last. */
    private static int turnsBack(Entity beast, IntFunction<Memory> news) {
        Hunter hunter = hunter(1);
        Memory memory = Memory.NONE;
        Position before = null;
        Entity now = beast;
        int back = 0;
        for (int time = 1; time <= 30; time++) {
            Memory told = news.apply(time);
            Situation turn = turn(now, time, new Memory(memory.lastSeen(), told.heard(), told.unseenAttack(),
                    memory.mind()));
            Plan plan = hunter.plan(turn);
            memory = Den.after(turn, plan);
            if (type(plan).equals("step")) {
                Position next = Den.stop(turn, to(plan));
                back += before != null && before.distanceTo(next) < 1e-6 ? 1 : 0;
                before = now.position();
                now = now.withPosition(next);
            }
        }
        return back;
    }

    @Test
    void withNothingToDoForLongItSleepsButNotWhileItFlees() {
        Entity lynx = beast("lynx", SELF, LEFT, 1.0);
        Hunter hunter = hunter(1);
        Situation first = turn(lynx, 10.0, Memory.NONE);
        Memory memory = Den.after(first, hunter.plan(first));
        assertThat(mind(hunter.plan(first)).awake()).as("one just made is awake").isEqualTo(10.0);
        assertThat(type(hunter.plan(turn(lynx, 39.9, memory)))).isEqualTo("step");
        Plan sleep = hunter.plan(turn(lynx, 40.0, memory));
        assertThat(sleep.actionSpec()).isEqualTo(Sleep.specFor());
        assertThat(mind(sleep)).extracting(Mind::awake, Mind::nerve).containsExactly(null, memory.mind().nerve());
        // Badly hurt, it hides and heals awake; a scratch doesn't keep it up.
        assertThat(type(hunter.plan(turn(beast("lynx", SELF, LEFT, 0.05), 40.0, memory)))).isEqualTo("wait");
        assertThat(type(hunter.plan(turn(beast("lynx", SELF, LEFT, 0.9), 40.0, memory)))).isEqualTo("sleep");
    }
}
