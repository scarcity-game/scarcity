package com.pessimisticit.scarcity.world.db;

import com.pessimisticit.scarcity.resourcemodel.ChangeBatch.Change;
import com.pessimisticit.scarcity.world.engine.AdvanceResult;
import com.pessimisticit.scarcity.world.engine.AreaSnapshot;
import com.pessimisticit.scarcity.world.engine.Fog;
import com.pessimisticit.scarcity.world.engine.LogEntry;
import com.pessimisticit.scarcity.world.engine.SeenAdvance;
import com.pessimisticit.scarcity.world.engine.SeenArea;
import com.pessimisticit.scarcity.world.engine.SeenEntry;
import com.pessimisticit.scarcity.world.engine.SnapshotEntry;
import com.pessimisticit.scarcity.world.model.rules.AreaView;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Keeps what clients are shown of an area with a user's character in step with it (docs/resources.md, "What a player
 * sees"): from the moment the character is in it, or on its way, until it dies. Joins the caller's transaction.
 */
final class ShownAreas {

    private final SeenAreas seenAreas;
    private final LogTable logTable;

    ShownAreas(SeenAreas seenAreas, LogTable logTable) {
        this.seenAreas = seenAreas;
        this.logTable = logTable;
    }

    /**
     * What clients are told of an advance.
     *
     * @param changes what changed in what they are shown
     * @param reload whether they load the area afresh instead
     * @param log the entries a player's character perceived, as it did; none in an area that is shown whole
     */
    record Shown(List<Change> changes, boolean reload, List<SeenEntry> log) {
    }

    /** The area as clients are shown it; empty when it is shown whole. */
    Optional<AreaView> view(String areaId) {
        return seenAreas.load(areaId).map(SeenArea::areaView);
    }

    /** Begins the view of an area just made, its log's first snapshot stored, if a user's character is in it. */
    void begin(AreaSnapshot snapshot) {
        if (snapshot.holdsCharacter()) {
            store(Fog.fresh(snapshot).seen());
        }
    }

    private SeenArea store(SeenArea seen) {
        seenAreas.begin(seen);
        logTable.showLatestSnapshot(seen.area().id(), seen);
        return seen;
    }

    /**
     * Follows {@code result}, the advance of {@code snapshot}; empty when the area is shown whole.
     *
     * @param first the advance's first log entry: a snapshot, when one was due
     */
    Optional<Shown> follow(AreaSnapshot snapshot, AdvanceResult result, LogEntry first) {
        Optional<SeenArea> known = seenAreas.load(snapshot.area().id());
        if (known.isEmpty() && !snapshot.holdsCharacter()) {
            return Optional.empty();
        }
        Fog fog = known.map(seen -> Fog.over(snapshot, seen)).orElseGet(() -> Fog.fresh(snapshot));
        SeenArea before = known.orElseGet(() -> store(fog.seen()));
        SeenAdvance advance = fog.follow(result);
        List<Change> changes = seenAreas.save(before, advance.after());
        List<SeenEntry> log = new ArrayList<>(advance.log());
        if (first instanceof SnapshotEntry entry) {
            log.add(before.snapshot(entry));
        }
        return Optional.of(new Shown(changes, known.isEmpty(), log));
    }

    /** Shows every area of {@code gameId} whole again; those that weren't. */
    List<String> lift(String gameId) {
        return seenAreas.lift(gameId);
    }
}
