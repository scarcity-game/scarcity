package com.pessimisticit.scarcity.observability;

import io.micrometer.tracing.Span;
import io.micrometer.tracing.Tracer;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

/**
 * Runs a step in a child span of the current one: started, in scope while the step runs, marked as an error
 * when the step throws, and always ended. An exception a {@link SpanAnswer} bean claims is tagged instead of
 * marked. A bean of every service that uses this lib ({@link ObservabilityAutoConfiguration}).
 *
 * <p>For work that already has an {@code Observation} (and wants its timer too), use that instead.
 */
public class Spans {

    private final Tracer tracer;
    private final List<SpanAnswer> answers;

    public Spans(Tracer tracer, List<SpanAnswer> answers) {
        this.tracer = tracer;
        this.answers = List.copyOf(answers);
    }

    /** {@code step}'s value, from inside a span named {@code name}. */
    public <T> T in(String name, Supplier<T> step) {
        return in(name, Map.of(), step);
    }

    /** {@code step}'s value, from inside a span named {@code name} with {@code tags}. */
    public <T> T in(String name, Map<String, String> tags, Supplier<T> step) {
        Span span = start(name);
        tags.forEach(span::tag);
        try (Tracer.SpanInScope ignored = tracer.withSpan(span)) {
            return step.get();
        } catch (RuntimeException e) {
            if (!answered(span, e)) {
                span.error(e);
            }
            throw e;
        } finally {
            span.end();
        }
    }

    /** Runs {@code step} inside a span named {@code name}. */
    public void in(String name, Runnable step) {
        in(name, () -> {
            step.run();
            return null;
        });
    }

    /** A started child of the current span, for a step that doesn't fit a lambda; the caller ends it. */
    public Span start(String name) {
        return tracer.nextSpan().name(name).start();
    }

    private boolean answered(Span span, RuntimeException exception) {
        for (SpanAnswer answer : answers) {
            if (answer.tag(span, exception)) {
                return true;
            }
        }
        return false;
    }
}
