package com.pessimisticit.scarcity.world.engine;

import static com.pessimisticit.scarcity.world.engine.Room.ORBITER;
import static com.pessimisticit.scarcity.world.engine.Room.PILLAR;
import static com.pessimisticit.scarcity.world.engine.Room.RAT;
import static org.assertj.core.api.Assertions.assertThat;

import com.pessimisticit.scarcity.world.model.ActionInProgress;
import com.pessimisticit.scarcity.world.model.Draw;
import com.pessimisticit.scarcity.world.model.Position;
import com.pessimisticit.scarcity.world.model.Timing;
import com.pessimisticit.scarcity.world.model.rules.MessageType;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/**
 * One log entry of each kind (docs/log.md), its body byte for byte as world-db
 * writes it to the database ({@link Golden}). See {@link Golden} for a
 * changed line.
 */
class LogEntryGoldenTest {

    private static final String PEBBLE = "entity:00000000-0000-4000-8000-00000000000e";

    private static ActionInProgress wait(double start, double end, long seq) {
        return new ActionInProgress("wait", Room.object("{\"duration\":" + (end - start) + "}"), start, end,
                Timing.END, seq);
    }

    private static List<LogEntry> oneOfEachKind() {
        Store store = new Store(Room.area(10.0)).put(PILLAR, Room.pillar()).put(ORBITER, Room.orbiter())
                .put(RAT, Room.rat(Room.repeatWait(1.0)));
        Draw.Gaussian hit = new Draw.Gaussian(2.0, 0.5, new Draw.Truncate(0.5, 4.0), 2.2);
        Map<String, Long> versions = Map.of(PILLAR, 2L, RAT, 3L, ORBITER, 4L);
        return List.of(
                new SnapshotEntry(1, store.snapshot()),
                new IntentEntry(new LogEntry.Head(2, 10.0, null, 2), ORBITER, Room.ORBITAL, Room.waitFor(1.5),
                        Room.object("{\"draw\":{\"u\":0.42},\"note\":\"not checked\"}")),
                new ActionStartEntry(
                        new LogEntry.Heading(MessageType.WAIT.tag(), new LogEntry.Head(3, 10.0, 2L, 2)), ORBITER,
                        wait(10.0, 11.5, 3),
                        null, Room.orbiter()).withVersions(versions::get),
                new ActionStartEntry(
                        new LogEntry.Heading(MessageType.WAIT.tag(), new LogEntry.Head(4, 10.0, null, 4)), RAT,
                        wait(10.0, 11.0, 4),
                        null, Room.rat(Room.repeatWait(1.0))).withVersions(versions::get),
                new EffectEntry(new LogEntry.Heading(MessageType.DAMAGE.tag(), new LogEntry.Head(5, 10.5, 3L, 2)),
                        new LoggedEffect("damage", Room.object(
                                "{\"target\":\"" + PILLAR + "\",\"mean\":2.0,\"sd\":0.5,\"min\":0.5,\"max\":4.0}")),
                        new EffectEntry.Outcome(Room.object("{\"hpBefore\":100.0,\"hpAfter\":97.8}"),
                        List.of(new LoggedDraw("damage", hit)),
                        List.of(LogChange.changed(PILLAR, Room.pillar()),
                                LogChange.created(PEBBLE, Room.state("""
                                        {"resourceKind":"entity","entityKind":"fixed","prototype":"pebble",
                                         "name":"pebble","position":{"x":5.0,"y":4.0},"radius":0.02}"""), Room.AREA),
                                LogChange.destroyed(RAT))),
                        List.of(new EffectEntry.ActedUpon(PILLAR, true), new EffectEntry.ActedUpon(ORBITER, false)))
                        .withVersions(versions::get),
                new ActionCancelledEntry(
                        new LogEntry.Heading(MessageType.WAIT.tag(), new LogEntry.Head(6, 10.5, 5L, 2)), RAT,
                        wait(10.0, 11.0, 4)),
                new ActionEndEntry(
                        new LogEntry.Heading(MessageType.WAIT.tag(), new LogEntry.Head(7, 11.5, 3L, 2)), ORBITER,
                        wait(10.0, 11.5, 3),
                        Room.object("{\"waited\":1.5}"), Room.orbiter()).withVersions(versions::get),
                new QueueEntry(new LogEntry.Head(8, 11.5, null, 8)),
                new CatchUpEntry(new LogEntry.Head(9, 1011.5, null, 9), 11.5, 1011.5),
                new ActionProgressEntry(new LogEntry.Heading(MessageType.MOVEMENT.tag().routine(), new LogEntry.Head(10,
                        1012.5, 3L, 2)), ORBITER,
                        new ActionInProgress("step", Room.object("{\"to\":{\"x\":6.0,\"y\":4.0}}"), 1011.5, 1015.5,
                                Timing.CHANNEL, 3L),
                        Room.object("{\"from\":{\"x\":8.0,\"y\":4.0},\"at\":{\"x\":7.5,\"y\":4.0},"
                                + "\"distance\":0.5}"),
                        Room.orbiter().withPosition(new Position(7.5, 4.0))).withVersions(versions::get),
                new ContactEntry(new LogEntry.Head(11, 1012.0, null, 11), ORBITER,
                        Room.object("{\"resources\":[\"" + ORBITER + "\",\"" + RAT + "\"],"
                                + "\"at\":[{\"x\":7.5,\"y\":4.0},{\"x\":7.0,\"y\":4.0}],\"distance\":0.5}")),
                new ActionInterruptedEntry(
                        new LogEntry.Heading(MessageType.MOVEMENT.tag(), new LogEntry.Head(12, 1012.0, 11L, 11)),
                        ORBITER,
                        new ActionInProgress("step", Room.object("{\"to\":{\"x\":6.0,\"y\":4.0}}"), 1011.5, 1015.5,
                                Timing.CHANNEL, 3L),
                        Room.object("{\"to\":{\"x\":6.0,\"y\":4.0},\"reached\":false,"
                                + "\"stoppedAt\":{\"x\":7.5,\"y\":4.0}}"),
                        Room.orbiter().withPosition(new Position(7.5, 4.0))).withVersions(versions::get));
    }

    @Test
    void everyKindOfEntryHasTheBodyOfItsGolden() {
        List<LogEntry> entries = oneOfEachKind();
        List<String> lines = entries.stream()
                .map(logEntry -> "{\"kind\":\"" + logEntry.kind().wire() + "\",\"body\":"
                        + logEntry.bodyJson().toString() + "}")
                .toList();

        Golden.assertLines("log-entries.jsonl", lines);
        assertThat(entries.stream().map(LogEntry::kind).distinct()).containsExactlyInAnyOrder(LogEntry.Kind.values());
    }
}
