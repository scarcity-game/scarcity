package com.pessimisticit.scarcity.world;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.pessimisticit.scarcity.world.engine.IntentRejected;
import io.micrometer.tracing.Span;
import io.micrometer.tracing.Tracer;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class SpansTest {

    private final Tracer tracer = mock(Tracer.class);
    private final Span span = mock(Span.class);
    private final Spans spans = new Spans(tracer);

    @BeforeEach
    void setUp() {
        when(tracer.nextSpan()).thenReturn(span);
        when(span.name("world.step")).thenReturn(span);
        when(span.start()).thenReturn(span);
        when(tracer.withSpan(span)).thenReturn(mock(Tracer.SpanInScope.class));
    }

    @Test
    void aStepRunsInsideItsSpanWithItsTagsAndEndsIt() {
        assertThat(spans.in("world.step", Map.of("scarcity.entity", "entity:1"), () -> 7)).isEqualTo(7);

        verify(tracer).withSpan(span);
        verify(span).tag("scarcity.entity", "entity:1");
        verify(span).end();
    }

    @Test
    void aRejectionIsTaggedNotAnError() {
        IntentRejected rejected = new IntentRejected(IntentRejected.Reason.NOT_CONTROLLED, "not yours");

        assertThatThrownBy(() -> spans.in("world.step", () -> {
            throw rejected;
        })).isSameAs(rejected);

        verify(span).tag("scarcity.rejected", "NOT_CONTROLLED");
        verify(span, never()).error(any());
        verify(span).end();
    }

    @Test
    void anyOtherFailureIsAnError() {
        IllegalStateException failure = new IllegalStateException("broken");

        assertThatThrownBy(() -> spans.in("world.step", () -> {
            throw failure;
        })).isSameAs(failure);

        verify(span).error(failure);
        verify(span).end();
    }
}
