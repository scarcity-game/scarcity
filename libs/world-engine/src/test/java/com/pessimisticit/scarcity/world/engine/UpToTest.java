package com.pessimisticit.scarcity.world.engine;

import static com.pessimisticit.scarcity.world.engine.Room.ORBITER;
import static com.pessimisticit.scarcity.world.engine.Room.PILLAR;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;

import com.pessimisticit.scarcity.world.model.ActionInProgress;
import com.pessimisticit.scarcity.world.model.ActionSpec;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Position;
import com.pessimisticit.scarcity.world.model.Timing;
import com.pessimisticit.scarcity.world.model.rules.Step;
import com.pessimisticit.scarcity.world.model.rules.UpTo;
import java.util.List;
import java.util.SplittableRandom;
import org.junit.jupiter.api.Test;

/** A {@code step} that ends when its mover is near enough to another (docs/actions.md, "Interruption"). */
class UpToTest {

    private static final String RAT = Room.RAT;
    private static final String CLOCK = "entity:00000000-0000-4000-8000-00000000000a";
    private static final String WALL = "entity:00000000-0000-4000-8000-0000000000d2";
    private static final double EXACT = 1e-6;

    /** The walker at (x, y), 1 m/s, radius 0.3. */
    private static Entity walker(double x, double y) {
        return Room.orbiter().withPosition(new Position(x, y)).withSpeed(1.0).withRadius(0.3);
    }

    /** A rat of radius 0.2 at (x, y) that goes to {@code places}, one at most, {@code speed} metres a second. */
    private static Entity rat(double x, double y, double speed, Position... places) {
        String steps = String.join(",", List.of(places).stream().map(to ->
                "{\"type\":\"step\",\"params\":{\"to\":{\"x\":" + to.x() + ",\"y\":" + to.y() + "}}}").toList());
        String behaviour = places.length == 0 ? Room.repeatWait(100.0)
                : "{\"kind\":\"repeat\",\"actionSpec\":" + steps + "}";
        return Room.rat(behaviour).withPosition(new Position(x, y)).withRadius(0.2).withSpeed(speed);
    }

    private static Store room(Entity walker, Entity rat) {
        return Room.walled(10.0).put(ORBITER, walker).put(RAT, rat);
    }

    private static ActionSpec step(double x, double y, String entity, double gap) {
        return Step.INSTANCE.spec(new Step.Params(new Position(x, y), new UpTo(entity, gap)));
    }

    private static AdvanceResult walk(Store store, ActionSpec step) {
        return store.advance(Room.intent(step), new ScriptedRandom());
    }

    private static double gap(Store store) {
        return store.state(ORBITER).position().distanceTo(store.state(RAT).position()) - 0.5;
    }

    private static List<ActionInterruptedEntry> interrupted(AdvanceResult result) {
        return Entries.of(result.log(), ActionInterruptedEntry.class, ORBITER);
    }

    private static void assertStoppedAt(double gap, Store store, AdvanceResult result) {
        assertThat(gap(store)).isCloseTo(gap, within(EXACT));
        assertThat(store.state(ORBITER).idle()).isTrue();
        assertThat(Entries.of(result.log(), ContactEntry.class)).isEmpty();
        ActionStartEntry start = Entries.of(result.log(), ActionStartEntry.class, ORBITER).getFirst();
        assertThat(interrupted(result)).singleElement().satisfies(entry -> {
            assertThat(entry.result().path("near").asString()).isEqualTo(RAT);
            assertThat(entry.result().path("reached").asBoolean()).isFalse();
            assertThat(entry.result().has("stoppedAt")).isTrue();
            assertThat(entry.cause()).isEqualTo(start.seq());
        });
    }

    @Test
    void twoThatCloseInStopAtTheDistance() {
        Store store = room(walker(1.0, 2.0), rat(9.0, 2.0, 1.7, new Position(1.0, 2.0)));
        AdvanceResult result = walk(store, step(5.5, 2.0, RAT, 3.0));
        assertStoppedAt(3.0, store, result);
        assertThat(result.area().time()).isCloseTo(10.0 + 4.5 / 2.7, within(EXACT));
    }

    @Test
    void oneThatWalksAwaySlowerIsCaughtUpWith() {
        Store store = room(walker(1.0, 2.0), rat(3.0, 2.0, 0.3, new Position(4.4, 2.0)));
        assertStoppedAt(0.5, store, walk(store, step(5.5, 2.0, RAT, 0.5)));
    }

    @Test
    void oneThatWalksAwayFasterIsNot() {
        Store store = room(walker(1.0, 2.0), rat(3.0, 2.0, 1.5, new Position(9.0, 2.0)));
        AdvanceResult result = walk(store, step(4.0, 2.0, RAT, 0.5));
        assertThat(interrupted(result)).isEmpty();
        assertThat(store.state(ORBITER).position()).isEqualTo(new Position(4.0, 2.0));
    }

    @Test
    void waysThatCrossAtAnAngleStopAtTheDistance() {
        Store store = room(walker(1.0, 1.0), rat(5.0, 5.0, 0.9, new Position(5.0, 1.0)));
        assertStoppedAt(1.3, store, walk(store, step(5.5, 1.7, RAT, 1.3)));
    }

    @Test
    void aTargetThatTurnsOnTheWayIsStoppedAtFromItsNewLine() {
        // It gets to (6, 2) after 1 s, waits there and does so again: from then on it stands still.
        Store store = room(walker(1.0, 2.0), rat(6.0, 3.0, 1.0, new Position(6.0, 2.0)));
        AdvanceResult result = walk(store, step(5.5, 2.0, RAT, 2.0));
        assertStoppedAt(2.0, store, result);
        assertThat(result.area().time()).isCloseTo(12.5, within(EXACT));
    }

    @Test
    void anotherEventAtTheVeryTimeItGetsThereDoesntHideIt() {
        // Near enough after exactly 1 s, as the clock's wait ends; its id comes before the walker's or after.
        for (String clock : List.of(CLOCK, "entity:00000000-0000-4000-8000-000000000001")) {
            Store store = room(walker(1.0, 2.0), rat(4.5, 2.0, 1.0))
                    .put(clock, Room.rat(Room.repeatWait(1.0)).withPosition(new Position(1.0, 7.0)));
            AdvanceResult result = walk(store, step(4.0, 2.0, RAT, 2.0));
            assertStoppedAt(2.0, store, result);
            assertThat(result.area().time()).isCloseTo(11.0, within(EXACT));
        }
    }

    /** Any two ways, with another's events in between that move both on part by part. */
    @Test
    void itIsExactWhateverTheWays() {
        SplittableRandom random = new SplittableRandom(1677);
        int stopped = 0;
        for (int i = 0; i < 400; i++) {
            Entity rat = rat(random.nextDouble(5.0, 9.0), random.nextDouble(1.0, 7.0), random.nextDouble(0.1, 3.0),
                    new Position(random.nextDouble(1.0, 9.0), random.nextDouble(1.0, 7.0)));
            Store store = room(walker(random.nextDouble(1.0, 4.0), random.nextDouble(1.0, 7.0)), rat)
                    .put(CLOCK, Room.rat(Room.repeatWait(random.nextDouble(0.05, 0.5)))
                            .withPosition(new Position(0.1, 0.1)));
            double gap = random.nextDouble(0.1, 2.0);
            Position to = store.state(ORBITER).position()
                    .toward(new Position(random.nextDouble(4.0, 9.0), random.nextDouble(1.0, 7.0)), 3.0);
            if (gap(store) > gap && !interrupted(walk(store, step(to.x(), to.y(), RAT, gap))).isEmpty()
                    && Entries.of(store.log(), ContactEntry.class).isEmpty()) {
                stopped++;
                assertThat(gap(store)).isCloseTo(gap, within(EXACT));
            }
        }
        assertThat(stopped).isGreaterThan(50);
    }

    @Test
    void aWallBetweenThemThenDoesntStopIt() {
        Store store = room(walker(1.0, 2.0), rat(4.0, 4.0, 1.0)).put(WALL, Room.wall(1.5, 2.8, 4.5, 3.0));
        AdvanceResult result = walk(store, step(5.0, 2.0, RAT, 2.0));
        assertThat(interrupted(result)).isEmpty();
        assertThat(store.state(ORBITER).position()).isEqualTo(new Position(5.0, 2.0));
    }

    @Test
    void oneThatIsNearerAlreadyWalksOn() {
        Store store = room(walker(1.0, 2.0), rat(3.0, 2.0, 1.0));
        AdvanceResult result = walk(store, step(2.0, 2.0, RAT, 5.0));
        assertThat(interrupted(result)).isEmpty();
        assertThat(result.area().time()).isEqualTo(11.0);
    }

    @Test
    void oneThatStartsJustThereWalksOn() {
        Store store = room(walker(1.0, 2.0), rat(3.5, 2.0, 1.0));
        AdvanceResult result = walk(store, step(2.0, 2.0, RAT, 2.0));
        assertThat(interrupted(result)).isEmpty();
        assertThat(result.area().time()).isEqualTo(11.0);
    }

    /** A rat that is gone 1 s into the step. */
    private static Entity dying() {
        return rat(6.0, 2.0, 1.0).withBehaviour(null).withActions(List.of("decay"))
                .withAction(new ActionInProgress("decay",
                        Room.object("{\"duration\":1.0}"), 10.0, 11.0,
                        Timing.END, null));
    }

    @Test
    void oneThatDiesOrIsGoneOnTheWayLeavesTheStepToItsEnd() {
        Store dies = room(walker(1.0, 2.0), dying());
        assertThat(interrupted(walk(dies, step(5.0, 2.0, RAT, 1.0)))).isEmpty();
        assertThat(dies.has(RAT)).isFalse();
        assertThat(dies.state(ORBITER).position()).isEqualTo(new Position(5.0, 2.0));

        Store gone = Room.walled(10.0).put(ORBITER, walker(1.0, 2.0));
        assertThat(interrupted(walk(gone, step(5.0, 2.0, RAT, 1.0)))).isEmpty();
        assertThat(gone.state(ORBITER).position()).isEqualTo(new Position(5.0, 2.0));
    }

    @Test
    void aStepUpToSomethingFixedStopsThereToo() {
        Store store = Room.walled(10.0).put(ORBITER, walker(1.0, 4.0)).put(PILLAR, Room.pillar());
        walk(store, step(5.0, 4.0, PILLAR, 0.4));
        assertThat(store.state(ORBITER).position().x()).isCloseTo(5.0 - 0.5 - 0.3 - 0.4, within(EXACT));
    }

    @Test
    void nobodyStepsUpToItself() {
        Store store = Room.walled(10.0).put(ORBITER, walker(1.0, 4.0));
        assertThatThrownBy(() -> walk(store, step(5.0, 4.0, ORBITER, 0.4))).isInstanceOf(IntentRejected.class)
                .hasMessageContaining("upTo");
    }

    @Test
    void withoutItTheParamIsntWritten() {
        assertThat(Step.INSTANCE.spec(new Step.Params(new Position(5.0, 4.0))).params())
                .isEqualTo(Room.object("{\"to\":{\"x\":5.0,\"y\":4.0}}"));
    }
}
