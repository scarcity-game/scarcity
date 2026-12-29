package com.pessimisticit.scarcity.world.play;

import com.pessimisticit.scarcity.resourcemodel.ResourceStore;
import com.pessimisticit.scarcity.world.db.AreaHead;
import com.pessimisticit.scarcity.world.db.AreaMemories;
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
 * acted unless an intelligence service did (docs/games.md, "Game status"). The engine checks
 * {@code ifVersion} (409) and the start rules (409, 422). Each step is a span (#592):
 * {@code world.advance.lock}, {@code world.area.load}, {@code world.engine}, {@code world.area.commit}
 * and {@code world.game.acted}.
 */
@Component
public class AreaAdvance {

    private static final Logger LOG = LoggerFactory.getLogger(AreaAdvance.class);

    private final ResourceStore resourceStore;
    private final AreaStorage areaStorage;
    private final Engines engines;
    private final GamePlay gamePlay;
    private final DistributionSummary events;

    AreaAdvance(ResourceStore resourceStore, AreaStorage areaStorage, Engines engines, GamePlay gamePlay,
            MeterRegistry meters) {
        this.resourceStore = resourceStore;
        this.areaStorage = areaStorage;
        this.engines = engines;
        this.gamePlay = gamePlay;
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
        Held held = hold(caller, request.entity());
        AreaHead head = held.head();
        AreaSnapshot snapshot = held.snapshot();
        Entity entity = held.entity();
        String areaId = head.areaId();
        AreaMemories areaMemories = areaStorage.memories(areaId);
        AdvanceResult result = engines.advance(snapshot, request.by(caller), head.nextSeq(), mind, areaMemories);
        areaStorage.commit(head, snapshot, result, areaMemories, true);
        gamePlay.acted(areaId, caller, head.now());
        events.record(result.log().stream().filter(AreaAdvance::isEvent).count());
        result.blocked().forEach((id, why) -> LOG.warn("{}: blocked in the advance: {}", id, why));
        return new Run(
                new Intents.Advanced(areaId, result.area().time(), result.lastSeq(), versionAfter(result, entity)),
                areaId, result);
    }

    /** An area locked for the transaction, with the entity in it that its controller is acting for. */
    private record Held(AreaHead head, AreaSnapshot snapshot, Entity entity) {
    }

    private Held hold(Controller caller, String id) {
        String areaId = resourceStore.areaOf(id).orElseThrow(() -> unknown(id));
        AreaHead head = areaStorage.begin(areaId);
        gamePlay.requirePlayable(areaId);
        AreaSnapshot snapshot = areaStorage.load(areaId);
        Entity entity = snapshot.entities().stream().filter(candidate -> candidate.id().equals(id)).findFirst()
                .orElseThrow(() -> unknown(id));
        if (!caller.equals(entity.controller())) {
            throw new IntentRejected(IntentRejected.Reason.NOT_CONTROLLED, "the caller doesn't control " + id);
        }
        return new Held(head, snapshot, entity);
    }

    /**
     * What an advance of no time would answer for {@code entity}, if it may act now; nothing is started or written.
     *
     * @throws IntentRejected as {@link #run} would, whatever the action
     */
    Intents.Advanced standing(Controller caller, String entity, Long ifVersion) {
        Held held = hold(caller, entity);
        engines.requireTurn(held.snapshot(), entity, ifVersion);
        return new Intents.Advanced(held.head().areaId(), held.snapshot().area().time(), held.head().lastSeq(),
                held.entity().version());
    }

    /**
     * Writes the queue into the area if its stored one is not what its entities give
     * (docs/actions.md, "Turns"); no game time passes. A right queue is offered to the turn outbox
     * as it is, so a turn stored before world dispatched it (or before a restart) is dispatched.
     *
     * @return whether it wrote the queue
     */
    public boolean refreshQueue(String areaId) {
        AreaHead head = areaStorage.begin(areaId);
        AreaSnapshot snapshot = areaStorage.load(areaId);
        Optional<AdvanceResult> result = engines.refresh(snapshot, head.nextSeq());
        if (result.isPresent()) {
            areaStorage.commitQueue(head, snapshot, result.get());
        } else {
            areaStorage.offerTurn(areaId, snapshot.area());
        }
        return result.isPresent();
    }

    /**
     * Tells subscribers to load {@code areaId} afresh (docs/resources.md, "Reload"), as a crossing does for a level it
     * made: a game made in this transaction, so the turn feed joins a controller to its first turn (#504).
     */
    public void announce(String areaId) {
        areaStorage.publishReload(areaId);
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
