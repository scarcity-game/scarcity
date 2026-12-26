package com.pessimisticit.scarcity.world.intelligence;

import com.pessimisticit.scarcity.world.db.TurnOutbox;
import com.pessimisticit.scarcity.world.engine.IntentRejected;
import com.pessimisticit.scarcity.world.model.ActionSpec;
import com.pessimisticit.scarcity.world.model.Controller;
import com.pessimisticit.scarcity.world.model.TurnAnswer;
import com.pessimisticit.scarcity.world.model.TurnRequest;
import com.pessimisticit.scarcity.world.play.IntentRequest;
import com.pessimisticit.scarcity.world.play.Intents;
import java.util.Locale;
import java.util.Optional;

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

    private final CommittedTurns committedTurns;
    private final IntelligenceClient intelligenceClient;
    private final Intents intents;

    TurnDispatch(CommittedTurns committedTurns, IntelligenceClient intelligenceClient, Intents intents) {
        this.committedTurns = committedTurns;
        this.intelligenceClient = intelligenceClient;
        this.intents = intents;
    }

    /**
     * @throws IntelligenceClient.Failed if the service gave no usable answer
     * @throws RuntimeException if world itself failed (the database): retried like a service failure
     */
    Result run(TurnOutbox.Due due) {
        Optional<TurnRequest> request = committedTurns.request(due);
        if (request.isEmpty()) {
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
                    ? new Result(Outcome.INVALID, new Refusal(answer.actionSpec(), e))
                    : new Result(Outcome.STALE, null);
        }
    }
}
