package com.pessimisticit.scarcity.world;

import com.pessimisticit.scarcity.world.engine.IntentRejected;
import com.pessimisticit.scarcity.world.model.Controller;
import io.micrometer.tracing.Span;
import io.micrometer.tracing.Tracer;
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
    private final TransactionTemplate tx;
    private final Tracer tracer;
    private final Spans spans;

    Intents(AreaAdvance areaAdvance, Crossing crossing, TransactionTemplate tx, Tracer tracer, Spans spans) {
        this.areaAdvance = areaAdvance;
        this.crossing = crossing;
        this.tx = tx;
        this.tracer = tracer;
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
        Span span = tracer.nextSpan().name("world.advance").tag("scarcity.entity", request.entity()).start();
        try (Tracer.SpanInScope ignored = tracer.withSpan(span)) {
            return tx.execute(s -> {
                spanCommit();
                AreaAdvance.Run run = areaAdvance.run(caller, request);
                spans.in("world.crossing", () -> crossing.carry(run.areaId(), run.result()));
                return run.advanced();
            });
        } catch (IntentRejected e) {
            span.tag("scarcity.rejected", e.reason().name());
            throw e;
        } catch (RuntimeException e) {
            span.error(e);
            throw e;
        } finally {
            span.end();
        }
    }

    /** A {@code world.advance.tx-commit} span from just before the transaction commits until it has. */
    private void spanCommit() {
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            private Span commit;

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
        });
    }
}
