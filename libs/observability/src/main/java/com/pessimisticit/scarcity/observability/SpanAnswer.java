package com.pessimisticit.scarcity.observability;

import io.micrometer.tracing.Span;

/**
 * An exception that is an answer, not a failure: a service's own kind of "no" (a rejected intent, say). A
 * {@link Spans} step that throws one gets the tags this gives it, and is not marked as an error.
 */
@FunctionalInterface
public interface SpanAnswer {

    /** Tags {@code span} and returns true when {@code exception} is this kind of answer; false leaves both alone. */
    boolean tag(Span span, RuntimeException exception);
}
