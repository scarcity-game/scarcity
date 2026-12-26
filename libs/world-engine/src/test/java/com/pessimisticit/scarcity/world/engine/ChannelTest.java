package com.pessimisticit.scarcity.world.engine;

import static com.pessimisticit.scarcity.world.engine.Room.ORBITER;
import static com.pessimisticit.scarcity.world.engine.Room.PILLAR;
import static com.pessimisticit.scarcity.world.engine.Room.RAT;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import com.pessimisticit.scarcity.world.engine.LogEntry.Kind;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Materials;
import com.pessimisticit.scarcity.world.model.Position;
import com.pessimisticit.scarcity.world.model.Timing;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * A channel (docs/actions.md, "Actions"): a step moves on before every event
 * while it runs, so others see the mover where it has got to, and it ends
 * early when something comes into its way.
 */
class ChannelTest {

    private static final String BLOCKER = "entity:00000000-0000-4000-8000-00000000000a";

    private static Store room() {
        return Room.walled(10.0).put(PILLAR, Room.pillar()).put(ORBITER, Room.orbiter());
    }

    private static <T extends LogEntry> List<T> of(AdvanceResult result, Class<T> type, String resource) {
        return Entries.of(result.log(), type, resource);
    }

    private static Position at(LogEntry entry) {
        return ((Entity) entry.changes().getFirst().state()).position();
    }

    @Test
    void aStepWithNothingElseHappeningIsAStartItsNoiseAndAnEnd() {
        AdvanceResult result = room().advance(Room.intent(Room.stepTo(8.0, 6.0)), new ScriptedRandom());

        assertThat(result.log().stream().map(LogEntry::kind))
                .containsExactly(Kind.INTENT, Kind.ACTION_START, Kind.EFFECT, Kind.ACTION_END);
        assertThat(Entries.as(result.log().get(1), ActionStartEntry.class).actionInProgress().timing())
                .isEqualTo(Timing.CHANNEL);
        assertThat(result.area().time()).isEqualTo(14.0);
    }

    @Test
    void aStepMovesOnAtEveryEventWhileItRunsAndIsWrittenOnce() {
        Store store = room().put(RAT, Room.rat(Room.repeatWait(1.0)));
        AdvanceResult result = store.advance(Room.intent(Room.stepTo(8.0, 6.0)), new ScriptedRandom());

        List<ActionProgressEntry> progress = of(result, ActionProgressEntry.class, ORBITER);
        assertThat(progress).extracting(LogEntry::time).containsExactly(11.0, 12.0, 13.0);
        assertThat(progress).extracting(ChannelTest::at).containsExactly(
                new Position(8.0, 4.5), new Position(8.0, 5.0), new Position(8.0, 5.5));
        ActionStartEntry start = of(result, ActionStartEntry.class, ORBITER).getFirst();
        assertThat(progress).allMatch(progressEntry ->
                progressEntry.cause() == start.seq() && progressEntry.root() == start.root());
        assertThat(progress.get(1).result()).isEqualTo(Room.object("""
                {"from":{"x":8.0,"y":4.5},"at":{"x":8.0,"y":5.0},"distance":0.5}"""));
        assertThat(of(result, ActionEndEntry.class, ORBITER).getFirst().time()).isEqualTo(14.0);
        assertThat(store.state(ORBITER).position()).isEqualTo(new Position(8.0, 6.0));
        assertThat(result.writes().stream().filter(write -> write.id().equals(ORBITER))).hasSize(1);
    }

    private static final String MOB = """
            {"resourceKind":"entity","entityKind":"mob","prototype":"rat","name":"blocker","position":{"x":%s,"y":%s},
             "speed":1.0,"radius":0.5,"actions":["step"],
             "behaviour":{"kind":"repeat","actionSpec":{"type":"step","params":{"to":{"x":%s,"y":%s}}}}}""";

    private static Entity mob(double x, double y, double toX, double toY) {
        return Room.state(MOB.formatted(x, y, toX, toY));
    }

    @Test
    void somethingThatMovesIntoTheWayInterruptsTheStepWhenItsEdgeIsReached() {
        Store store = room().put(RAT, Room.rat(Room.repeatWait(1.0))).put(BLOCKER, mob(6.0, 6.0, 8.0, 6.0));
        AdvanceResult result = store.advance(Room.intent(Room.stepTo(8.0, 6.5)), new ScriptedRandom());

        ContactEntry contact = Entries.of(result.log(), ContactEntry.class).getFirst();
        assertThat(contact.time()).as("exactly when the edges touch, not at the next event").isEqualTo(13.0);
        assertThat(contact.result().get("resources")).hasSize(2);
        assertThat(contact.result().get("distance").asDouble()).isEqualTo(0.5);
        ActionInterruptedEntry interrupted = of(result, ActionInterruptedEntry.class, ORBITER).getFirst();
        assertThat(interrupted.cause()).isEqualTo(contact.seq());
        assertThat(interrupted.time()).isEqualTo(13.0);
        assertThat(interrupted.result()).isEqualTo(Room.object("""
                {"to":{"x":8.0,"y":6.5},"reached":false,"stoppedAt":{"x":8.0,"y":5.5}}"""));
        assertThat(of(result, ActionEndEntry.class, ORBITER)).as("an interrupted action does not end").isEmpty();
        assertThat(of(result, ActionInterruptedEntry.class, BLOCKER)).as("the blocker was not moving").isEmpty();
        assertThat(store.state(ORBITER).position()).isEqualTo(new Position(8.0, 5.5));
        assertThat(result.area().time()).isEqualTo(13.0);
    }

    @Test
    void aWallInterruptsTheStepAtTheMoversRadiusAndIsLoggedAsTheContact() {
        String wall = "entity:00000000-0000-4000-8000-0000000000b1";
        Entity stone = Materials.standard().get("granite").wall(List.of(
                new Position(7.0, 6.0), new Position(9.0, 6.0), new Position(9.0, 6.5), new Position(7.0, 6.5)));
        Store store = room().put(ORBITER, Room.orbiter().withRadius(0.3)).put(wall, stone);
        AdvanceResult result = store.advance(Room.intent(Room.stepTo(8.0, 6.5)), new ScriptedRandom());

        ContactEntry contact = Entries.of(result.log(), ContactEntry.class).getFirst();
        assertThat(contact.time()).as("from y 4.0 to 5.7, at speed 0.5").isCloseTo(13.4, within(1e-9));
        assertThat(contact.result().get("resources").get(1).asText()).isEqualTo(wall);
        assertThat(contact.result().get("distance").asDouble()).as("the mover's radius").isEqualTo(0.3);
        assertThat(of(result, ActionInterruptedEntry.class, ORBITER).getFirst().cause()).isEqualTo(contact.seq());
        assertThat(store.state(ORBITER).position().y()).isCloseTo(5.7, within(1e-9));
    }

    @Test
    void twoMoversThatMeetAreBothInterruptedAtTheContact() {
        Store store = room().put(BLOCKER, mob(8.0, 7.0, 8.0, 5.0));
        AdvanceResult result = store.advance(Room.intent(Room.stepTo(8.0, 6.5)), new ScriptedRandom());

        ContactEntry contact = Entries.of(result.log(), ContactEntry.class).getFirst();
        assertThat(contact.time()).isCloseTo(10.0 + 5.0 / 3.0, within(1e-9));
        assertThat(contact.resource()).as("the lower id of the pair").isEqualTo(ORBITER);
        assertThat(of(result, ActionInterruptedEntry.class, ORBITER)).singleElement()
                .satisfies(entry -> assertThat(entry.cause()).isEqualTo(contact.seq()));
        assertThat(of(result, ActionInterruptedEntry.class, BLOCKER)).singleElement()
                .satisfies(entry -> assertThat(entry.cause()).isEqualTo(contact.seq()));
        double gap = store.state(BLOCKER).position().y() - store.state(ORBITER).position().y();
        assertThat(gap).as("their edges touch").isCloseTo(0.5, within(1e-9));
    }

    @Test
    void aStepIntoTheRoomsWallIsInterruptedThere() {
        Store store = room();
        store.put(ORBITER, store.state(ORBITER).withRadius(0.5));
        AdvanceResult result = store.advance(Room.intent(Room.stepTo(9.8, 4.0)), new ScriptedRandom());

        ContactEntry contact = Entries.of(result.log(), ContactEntry.class).getFirst();
        assertThat(contact.result().get("resources").get(1).asString()).isEqualTo(Room.EAST_WALL);
        assertThat(store.state(ORBITER).position().x()).isCloseTo(9.5, within(1e-9));
    }
}
