package com.pessimisticit.scarcity.world.play;

import com.pessimisticit.scarcity.observability.Spans;
import com.pessimisticit.scarcity.world.engine.Decider;
import com.pessimisticit.scarcity.world.engine.IntentRejected;
import com.pessimisticit.scarcity.world.model.Controller;
import com.pessimisticit.scarcity.world.model.Mind;
import io.micrometer.tracing.Span;
import java.util.Map;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Runs one intent as one advance in one transaction, inside a
 * {@code world.advance} span (docs/actions.md, "Intents"). A rejection rolls
 * the transaction back: nothing is written. Inside it, {@code world.crossing} carries departures and
 * {@code world.advance.tx-commit} is the database commit (#592).
 */
@Component
public class Intents {

    private final AreaAdvance areaAdvance;
    private final Crossing crossing;
    private final GameEnd gameEnd;
    private final TransactionTemplate tx;
    private final Spans spans;

    Intents(AreaAdvance areaAdvance, Crossing crossing, GameEnd gameEnd, TransactionTemplate tx, Spans spans) {
        this.areaAdvance = areaAdvance;
        this.crossing = crossing;
        this.gameEnd = gameEnd;
        this.tx = tx;
        this.spans = spans;
    }

    /**
     * The 200 body: the area's new time and log seq, and the entity's version
     * after the advance (null when the advance destroyed it).
     */
    public record Advanced(String area, double time, long logSeq, Long version) {
    }

    /**
     * @throws IntentRejected if the intent can't start; nothing was written
     */
    public Advanced post(Controller caller, IntentRequest request) {
        return post(caller, request, Extras.NONE);
    }

    /**
     * {@link #post} of what an intelligence service answered for a turn, and {@code mind}, what it keeps in mind for
     * the mob, saved with it; null leaves that as it was. Not on the intents API: only a turn's answer carries one.
     */
    public Advanced decided(Controller caller, IntentRequest request, Mind mind) {
        return post(caller, request, new Extras(mind, Decider.NONE));
    }

    /**
     * {@link #post} and, in the same advance, the turns after it that {@code extras} has decided on.
     */
    Advanced post(Controller caller, IntentRequest request, Extras extras) {
        return spans.in("world.advance", Map.of("scarcity.entity", request.entity()), () -> tx.execute(_ -> {
            spanCommit();
            AreaAdvance.Run run = areaAdvance.run(caller, request, extras);
            spans.in("world.crossing", () -> crossing.carry(run.areaId(), run.result()));
            gameEnd.after(run.areaId(), run.result());
            return run.advanced();
        }));
    }

    /**
     * Where things stand for {@code entity}, which {@code caller} may act for now: what an advance of no time would
     * answer. It checks all that an intent's advance does but the action.
     *
     * @param ifVersion the entity version the choice was made on; null: any
     * @throws IntentRejected if an intent for it would be, whatever its action
     */
    public Advanced standing(Controller caller, String entity, Long ifVersion) {
        return tx.execute(_ -> areaAdvance.standing(caller, entity, ifVersion));
    }

    /** A {@code world.advance.tx-commit} span from just before the transaction commits until it has. */
    private void spanCommit() {
        TransactionSynchronizationManager.registerSynchronization(new CommitSpan(spans));
    }

    /** The span of {@link #spanCommit}. */
    private static final class CommitSpan implements TransactionSynchronization {
        private final Spans spans;
        private Span commit;

        private CommitSpan(Spans spans) {
            this.spans = spans;
        }

        @Override
        public void beforeCommit(boolean readOnly) {
            commit = spans.start("world.advance.tx-commit");
        }

        @Override
        public void afterCompletion(int status) {
            if (commit != null) {
                commit.end();
            }
        }
    }
}
