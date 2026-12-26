package com.pessimisticit.scarcity.world.engine;

import static org.assertj.core.api.Assertions.assertThat;

import com.pessimisticit.scarcity.world.model.Area;
import com.pessimisticit.scarcity.world.model.Entity;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/** The rules of docs/log.md and docs/actions.md every advance must keep. */
final class Invariants {

    private Invariants() {
    }

    static void check(AreaSnapshot before, AdvanceResult result, long nextSeq) {
        check(before, result, nextSeq, true);
    }

    /** A warm-up has no intent entry, and its first entry may be after the area's time (a catch-up). */
    static void checkWarmUp(AreaSnapshot before, AdvanceResult result, long nextSeq) {
        check(before, result, nextSeq, false);
    }

    /** Exactly {@code expectedCount} intent entries: an advance with no decider has only its caller's. */
    static void intents(AdvanceResult result, int expectedCount) {
        assertThat(result.log().stream().filter(entry -> entry.kind() == LogEntry.Kind.INTENT)).hasSize(expectedCount);
    }

    private static void check(AreaSnapshot before, AdvanceResult result, long nextSeq, boolean intent) {
        List<LogEntry> log = result.log();
        assertThat(log).isNotEmpty();
        // The caller's intent first, if any; then one per turn a Decider decided, each its own root.
        if (intent) {
            assertThat(log.getFirst().kind()).isEqualTo(LogEntry.Kind.INTENT);
            assertThat(log.getFirst().time()).isEqualTo(before.area().time());
        }
        assertThat(log.getLast().time()).as("area time is the last entry's").isEqualTo(result.area().time());
        assertThat(result.areaVersion()).isEqualTo(before.area().version() + 1);
        Map<Long, Long> rootBySeq = new HashMap<>();
        for (int i = 0; i < log.size(); i++) {
            LogEntry entry = log.get(i);
            assertThat(entry.seq()).as("gapless seq").isEqualTo(nextSeq + i);
            if (i > 0) {
                assertThat(entry.time()).as("time never decreases").isGreaterThanOrEqualTo(log.get(i - 1).time());
            }
            assertThat(entry.root()).as("root of " + entry.seq()).isEqualTo(expectedRoot(entry, rootBySeq, before));
            rootBySeq.put(entry.seq(), entry.root());
        }
        checkWrites(before, result);
    }

    private static long expectedRoot(LogEntry entry, Map<Long, Long> rootBySeq, AreaSnapshot before) {
        if (entry.cause() == null) {
            return entry.seq();
        }
        assertThat(entry.cause()).as("cause before " + entry.seq()).isLessThan(entry.seq());
        Long inAdvance = rootBySeq.get(entry.cause());
        return inAdvance != null ? inAdvance : before.roots().getOrDefault(entry.cause(), entry.cause());
    }

    /** One write per entity, each covered by an entry with its version, and every logged version is a written one. */
    private static void checkWrites(AreaSnapshot before, AdvanceResult result) {
        Set<String> existing = new HashSet<>();
        before.entities().forEach(entity -> existing.add(entity.id()));
        existing.addAll(before.cells().keySet());
        before.items().values().forEach(items -> items.forEach(item -> existing.add(item.id())));
        Map<String, Write> byId = new HashMap<>();
        for (Write write : result.writes()) {
            assertThat(byId.put(write.id(), write)).as("one write of " + write.id()).isNull();
            assertThat(existing.contains(write.id()))
                    .as(write.id() + " existed")
                    .isEqualTo(write.op() != Write.Op.CREATED);
        }
        List<LogChange> changes = result.log().stream().flatMap(entry -> entry.changes().stream()).toList();
        for (LogChange change : changes) {
            Write loggedWrite = byId.get(change.id());
            Long expected = loggedWrite == null || change.op() == LogChange.Op.DESTROYED ? null : loggedWrite.version();
            assertThat(change.version()).as("logged version of " + change.id()).isEqualTo(expected);
        }
        for (Write write : result.writes()) {
            assertThat(changes).as("an entry covers " + write.id())
                    .anyMatch(change -> change.id().equals(write.id())
                            && Objects.equals(change.version(), write.version()));
        }
    }

    /**
     * Nothing due at or before the area's time is left, and the game is waiting for a decision, or
     * no player, npc or arrival is left and the area stands still.
     */
    static void afterApply(Area area, Collection<Entity> entities) {
        double time = area.time();
        for (Entity entity : entities) {
            if (entity.actionInProgress() != null) {
                assertThat(entity.actionInProgress().end()).as(entity.id() + " pending").isGreaterThan(time);
            }
        }
        List<Entity> controlled = entities.stream()
                .filter(entity -> entity.controller() != null).toList();
        boolean occupied = entities.stream().anyMatch(Entity::occupies);
        assertThat(!occupied || controlled.isEmpty() || controlled.stream().anyMatch(Entity::idle))
                .as("a controlled entity is idle").isTrue();
    }
}
