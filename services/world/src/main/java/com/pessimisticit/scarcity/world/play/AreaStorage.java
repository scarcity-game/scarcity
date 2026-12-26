package com.pessimisticit.scarcity.world.play;

import com.pessimisticit.scarcity.observability.Spans;
import com.pessimisticit.scarcity.world.db.AreaHead;
import com.pessimisticit.scarcity.world.db.AreaLock;
import com.pessimisticit.scarcity.world.db.AreaMemories;
import com.pessimisticit.scarcity.world.db.AreaRepository;
import com.pessimisticit.scarcity.world.db.MobMemories;
import com.pessimisticit.scarcity.world.engine.AdvanceResult;
import com.pessimisticit.scarcity.world.engine.AreaSnapshot;
import com.pessimisticit.scarcity.world.model.Area;
import java.time.Clock;
import org.springframework.stereotype.Component;

/**
 * The stored area around an advance, in the caller's transaction: its lock, its load, its commit and its mobs'
 * memories. The lock, the load and the commit are spans (#592).
 */
@Component
class AreaStorage {

    private final AreaLock areaLock;
    private final Clock clock;
    private final AreaRepository areaRepository;
    private final MobMemories mobMemories;
    private final Spans spans;

    AreaStorage(AreaLock areaLock, Clock clock, AreaRepository areaRepository, MobMemories mobMemories, Spans spans) {
        this.areaLock = areaLock;
        this.clock = clock;
        this.areaRepository = areaRepository;
        this.mobMemories = mobMemories;
        this.spans = spans;
    }

    /** Locks {@code areaId} for this transaction: its head, with the advance's wall time. */
    AreaHead begin(String areaId) {
        return spans.in("world.advance.lock", () -> areaLock.begin(areaId, clock.instant()));
    }

    AreaSnapshot load(String areaId) {
        return spans.in("world.area.load", () -> areaRepository.load(areaId));
    }

    AreaMemories memories(String areaId) {
        return mobMemories.load(areaId);
    }

    /**
     * Commits an advance and what its mobs remember.
     *
     * @param publish as {@link AreaRepository#commit(AreaHead, AreaSnapshot, AdvanceResult, String, boolean)}
     */
    void commit(AreaHead head, AreaSnapshot snapshot, AdvanceResult result, AreaMemories areaMemories,
            boolean publish) {
        // null: the publisher takes the current span's traceparent, world.area.commit's.
        spans.in("world.area.commit", () -> {
            areaRepository.commit(head, snapshot, result, null, publish);
            mobMemories.save(areaMemories);
        });
    }

    /** Commits a queue written with no game time passed: no mob took a turn. */
    void commitQueue(AreaHead head, AreaSnapshot snapshot, AdvanceResult result) {
        areaRepository.commit(head, snapshot, result, null);
    }

    void offerTurn(String areaId, Area area) {
        areaRepository.offerTurn(areaId, area);
    }

    /** Locks {@code areaId} and tells subscribers to load it afresh (docs/resources.md, "Reload"). */
    void publishReload(String areaId) {
        areaRepository.publishReload(areaId, begin(areaId).lastSeq(), null);
    }
}
