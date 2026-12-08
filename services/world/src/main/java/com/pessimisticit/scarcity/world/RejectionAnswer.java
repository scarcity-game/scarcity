package com.pessimisticit.scarcity.world;

import com.pessimisticit.scarcity.observability.SpanAnswer;
import com.pessimisticit.scarcity.world.engine.IntentRejected;
import io.micrometer.tracing.Span;
import org.springframework.stereotype.Component;

/** A rejected intent is an answer, not a failure: its span is tagged {@code scarcity.rejected} with the reason. */
@Component
class RejectionAnswer implements SpanAnswer {

    @Override
    public boolean tag(Span span, RuntimeException exception) {
        if (exception instanceof IntentRejected rejected) {
            span.tag("scarcity.rejected", rejected.reason().name());
            return true;
        }
        return false;
    }
}
