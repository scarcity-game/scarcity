package com.pessimisticit.scarcity.world.play;

import com.pessimisticit.scarcity.observability.Spans;
import com.pessimisticit.scarcity.resourcemodel.ResourceStore;
import com.pessimisticit.scarcity.world.db.AreaHead;
import com.pessimisticit.scarcity.world.db.AreaMemories;
import com.pessimisticit.scarcity.world.db.AreaRepository;
import com.pessimisticit.scarcity.world.db.MobMemories;
import com.pessimisticit.scarcity.world.engine.AdvanceResult;
import com.pessimisticit.scarcity.world.engine.AreaSnapshot;
import com.pessimisticit.scarcity.world.engine.IntentRejected;
import com.pessimisticit.scarcity.world.engine.LogEntry;
import com.pessimisticit.scarcity.world.engine.Write;
import com.pessimisticit.scarcity.world.model.Controller;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Mind;
import io.micrometer.core.instrument.DistributionSummary;
import io.micrometer.core.instrument.MeterRegistry;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * One intent's advance, inside the caller's transaction: lock the area, check that its game can be played
 * (409), load it, check that the caller controls the entity (403), advance, commit, and note that someone
 * acted unless an intelligence service did (docs/resources.md, "Game status"). The engine checks
 * {@code ifVersion} (409) and the start rules (409, 422). Each step is a span (#592):
 * {@code world.advance.lock}, {@code world.area.load}, {@code world.engine}, {@code world.area.commit}
 * and {@code world.game.acted}.
 */
@Component
public class AreaAdvance {

    private static final Logger LOG = LoggerFactory.getLogger(AreaAdvance.class);

    private final ResourceStore resourceStore;
    private final AreaLocks areaLocks;
    private final AreaRepository areaRepository;
    private final MobMemories mobMemories;
    private final Engines engines;
    private final GamePlay gamePlay;
    private final DistributionSummary events;
    private final Spans spans;

    AreaAdvance(ResourceStore resourceStore, AreaLocks areaLocks, AreaRepository areaRepository,
            MobMemories mobMemories, Engines engines, GamePlay gamePlay, MeterRegistry meters, Spans spans) {
        this.resourceStore = resourceStore;
        this.areaLocks = areaLocks;
        this.areaRepository = areaRepository;
        this.mobMemories = mobMemories;
        this.engines = engines;
        this.gamePlay = gamePlay;
        this.spans = spans;
        this.events = DistributionSummary.builder("world.advance.events")
                .description("action starts and ends processed by one advance")
                .register(meters);
    }

    /**
     * @param advanced the 200 body
     * @param areaId the area that advanced
     * @param result what the advance did, for the caller to carry its departures
     */
    record Run(Intents.Advanced advanced, String areaId, AdvanceResult result) {
    }

    /**
     * @param mind what an intelligence service answered to keep in mind, with the intent; null for none
     * @throws IntentRejected if the intent can't start; the caller rolls back
     */
    Run run(Controller caller, IntentRequest request, Mind mind) {
        String areaId = resourceStore.areaOf(request.entity()).orElseThrow(() -> unknown(request.entity()));
        AreaHead head = areaLocks.begin(areaId);
        gamePlay.requirePlayable(areaId);
        AreaSnapshot snapshot = spans.in("world.area.load", () -> areaRepository.load(areaId));
        Entity entity = snapshot.entities().stream().filter(candidate -> candidate.id().equals(request.entity())).findFirst()
                .orElseThrow(() -> unknown(request.entity()));
        if (!caller.equals(entity.controller())) {
            throw new IntentRejected(IntentRejected.Reason.NOT_CONTROLLED,
                    "the caller doesn't control " + entity.id());
        }
        AreaMemories areaMemories = mobMemories.load(areaId);
        AdvanceResult result = spans.in("world.engine",
                () -> engines.advance(snapshot, request.by(caller), head.nextSeq(), mind, areaMemories));
        // null: the publisher takes the current span's traceparent, world.area.commit's.
        spans.in("world.area.commit", () -> {
            areaRepository.commit(head, snapshot, result, null);
            mobMemories.save(areaMemories);
        });
        spans.in("world.game.acted", () -> gamePlay.acted(areaId, caller, head.now()));
        events.record(result.log().stream().filter(AreaAdvance::isEvent).count());
        result.blocked().forEach((id, why) -> LOG.warn("{}: blocked in the advance: {}", id, why));
        return new Run(new Intents.Advanced(areaId, result.area().time(), result.lastSeq(), versionAfter(result, entity)),
                areaId, result);
    }

    /**
     * Writes the queue into the area if its stored one is not what its entities give
     * (docs/actions.md, "Turns"); no game time passes. A right queue is offered to the turn outbox
     * as it is, so a turn stored before world dispatched it (or before a restart) is dispatched.
     *
     * @return whether it wrote the queue
     */
    public boolean refreshQueue(String areaId) {
        AreaHead head = areaLocks.begin(areaId);
        AreaSnapshot snapshot = spans.in("world.area.load", () -> areaRepository.load(areaId));
        Optional<AdvanceResult> result = engines.refresh(snapshot, head.nextSeq());
        if (result.isPresent()) {
            areaRepository.commit(head, snapshot, result.get(), null);
        } else {
            areaRepository.offerTurn(areaId, snapshot.area());
        }
        return result.isPresent();
    }

    /**
     * Tells subscribers to load {@code areaId} afresh (docs/resources.md, "Reload"), as a crossing does for a level it
     * made: a game made in this transaction, so the turn feed joins a controller to its first turn (#504).
     */
    public void announce(String areaId) {
        AreaHead head = areaLocks.begin(areaId);
        areaRepository.publishReload(areaId, head.lastSeq(), null);
    }

    private static IntentRejected unknown(String entity) {
        return new IntentRejected(IntentRejected.Reason.UNKNOWN_ENTITY, "unknown entity " + entity);
    }

    private static boolean isEvent(LogEntry logEntry) {
        return logEntry.kind().event();
    }

    /** Null when the advance destroyed it. */
    private static Long versionAfter(AdvanceResult result, Entity entity) {
        Optional<Write> write = result.write(entity.id());
        return write.isPresent() ? write.get().version() : Long.valueOf(entity.version());
    }
}
