package com.pessimisticit.scarcity.observability;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import io.micrometer.tracing.Span;
import io.micrometer.tracing.Tracer;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class SpansTest {

    /** A service's "no": an answer, not a failure. */
    static final class Refused extends RuntimeException {
        Refused() {
            super("refused");
        }
    }

    private final Tracer tracer = mock(Tracer.class);
    private final Span span = mock(Span.class);
    private final SpanAnswer refusals = (span, exception) -> {
        if (exception instanceof Refused) {
            span.tag("refused", "true");
            return true;
        }
        return false;
    };
    private final Spans spans = new Spans(tracer, List.of(refusals));

    @BeforeEach
    void setUp() {
        when(tracer.nextSpan()).thenReturn(span);
        when(span.name("step")).thenReturn(span);
        when(span.start()).thenReturn(span);
        when(tracer.withSpan(span)).thenReturn(mock(Tracer.SpanInScope.class));
    }

    @Test
    void aStepRunsInsideItsSpanWithItsTagsAndEndsIt() {
        assertThat(spans.in("step", Map.of("scarcity.entity", "entity:1"), () -> 7)).isEqualTo(7);

        verify(tracer).withSpan(span);
        verify(span).tag("scarcity.entity", "entity:1");
        verify(span).end();
    }

    @Test
    void anAnswerIsTaggedNotAnError() {
        Refused refused = new Refused();

        assertThatThrownBy(() -> spans.in("step", () -> {
            throw refused;
        })).isSameAs(refused);

        verify(span).tag("refused", "true");
        verify(span, never()).error(any());
        verify(span).end();
    }

    @Test
    void anyOtherFailureIsAnError() {
        IllegalStateException failure = new IllegalStateException("broken");

        assertThatThrownBy(() -> spans.in("step", () -> {
            throw failure;
        })).isSameAs(failure);

        verify(span).error(failure);
        verify(span).end();
    }
}
