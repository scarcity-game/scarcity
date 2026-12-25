package com.pessimisticit.scarcity.world.intelligence;

import com.pessimisticit.scarcity.observability.Spans;
import com.pessimisticit.scarcity.resourcemodel.ResourceNotFoundException;
import com.pessimisticit.scarcity.world.db.AreaRepository;
import com.pessimisticit.scarcity.world.db.MobMemories;
import com.pessimisticit.scarcity.world.db.TurnOutbox;
import com.pessimisticit.scarcity.world.engine.AreaSnapshot;
import com.pessimisticit.scarcity.world.engine.IntentRejected;
import com.pessimisticit.scarcity.world.model.ActionSpec;
import com.pessimisticit.scarcity.world.model.Controller;
import com.pessimisticit.scarcity.world.model.Turn;
import com.pessimisticit.scarcity.world.model.TurnAnswer;
import com.pessimisticit.scarcity.world.model.TurnRequest;
import com.pessimisticit.scarcity.world.play.IntentRequest;
import com.pessimisticit.scarcity.world.play.Intents;
import java.util.Locale;
import java.util.Optional;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * One claimed turn (docs/actions.md, "Intelligence services"): read the committed area, ask the
 * service, apply its answer as the principal's intent. Holds no area lock while the service thinks;
 * the intent's advance takes it, and {@code ifVersion} turns a lost race into a stale turn.
 */
class TurnDispatch {

    /** How a dispatch ended. */
    enum Outcome {
        /** The intent was applied; the advance wrote the area's next turn. */
        APPLIED,
        /** A newer turn exists, or the entity is gone: the turn is dropped. */
        STALE,
        /** Applying the answer was refused as invalid (422): retried, the service draws afresh. */
        INVALID;

        String tag() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    /** How a dispatch ended; {@code refusal} is set exactly when it was refused as invalid. */
    record Result(Outcome outcome, Refusal refusal) {
    }

    /** An answer world refused, and why. */
    record Refusal(ActionSpec actionSpec, IntentRejected rejection) {
    }

    private final AreaRepository areaRepository;
    private final MobMemories mobMemories;
    private final IntelligenceProperties intelligenceProperties;
    private final IntelligenceClient intelligenceClient;
    private final Intents intents;
    private final Spans spans;
    private final TransactionTemplate readOnly;

    TurnDispatch(AreaRepository areaRepository, MobMemories mobMemories, IntelligenceProperties intelligenceProperties,
            IntelligenceClient intelligenceClient, Intents intents,
            TransactionTemplate readOnly, Spans spans) {
        this.spans = spans;
        this.areaRepository = areaRepository;
        this.mobMemories = mobMemories;
        this.intelligenceProperties = intelligenceProperties;
        this.intelligenceClient = intelligenceClient;
        this.intents = intents;
        this.readOnly = readOnly;
    }

    /**
     * @throws IntelligenceClient.Failed if the service gave no usable answer
     * @throws RuntimeException if world itself failed (the database): retried like a service failure
     */
    Result run(TurnOutbox.Due due) {
        Optional<TurnRequest> request = spans.in("world.intelligence.context",
                () -> readOnly.execute(_ -> request(due)));
        if (request == null || request.isEmpty()) {
            return new Result(Outcome.STALE, null);
        }
        TurnAnswer answer = intelligenceClient.turn(due.principal(), request.get());
        IntentRequest intent = new IntentRequest(due.entity(), answer.actionSpec(), request.get().version(),
                answer.reported());
        try {
            intents.decided(new Controller.Service(due.principal()), intent, answer.mind());
            return new Result(Outcome.APPLIED, null);
        } catch (IntentRejected e) {
            return e.reason() == IntentRejected.Reason.INVALID
                    ? new Result(Outcome.INVALID, new Refusal(answer.actionSpec(), e)) : new Result(Outcome.STALE, null);
        }
    }

    /** Empty when the area's turn isn't this one any more. */
    private Optional<TurnRequest> request(TurnOutbox.Due due) {
        AreaSnapshot snapshot;
        try {
            snapshot = areaRepository.load(due.areaId());
        } catch (ResourceNotFoundException e) {
            return Optional.empty();
        }
        Turn up = snapshot.area().activeEntity();
        if (up == null || !up.entity().equals(due.entity()) || up.since() != due.since()) {
            return Optional.empty();
        }
        IntelligenceProperties.Service service = intelligenceProperties.services().get(due.principal());
        return TurnContexts.of(snapshot, due.entity(), due.since(), service,
                mobMemories.load(due.areaId()));
    }
}
