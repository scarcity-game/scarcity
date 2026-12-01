package com.pessimisticit.scarcity.world;

import com.pessimisticit.scarcity.world.engine.IntentRejected;
import io.micrometer.tracing.Span;
import io.micrometer.tracing.Tracer;
import java.util.Map;
import java.util.function.Supplier;
import org.springframework.stereotype.Component;

/**
 * Runs a step of an advance in a child span of the current one, so a trace names where an advance's time
 * goes (#592). A rejection is an answer, not a failure: it tags {@code scarcity.rejected}, as
 * {@code world.advance} does, and only other exceptions mark the span as an error.
 */
@Component
class Spans {

    private final Tracer tracer;

    Spans(Tracer tracer) {
        this.tracer = tracer;
    }

    /** {@code step}'s value, from inside a span named {@code name}. */
    <T> T in(String name, Supplier<T> step) {
        return in(name, Map.of(), step);
    }

    /** {@code step}'s value, from inside a span named {@code name} with {@code tags}. */
    <T> T in(String name, Map<String, String> tags, Supplier<T> step) {
        Span span = start(name);
        tags.forEach(span::tag);
        try (Tracer.SpanInScope ignored = tracer.withSpan(span)) {
            return step.get();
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

    /** Runs {@code step} inside a span named {@code name}. */
    void in(String name, Runnable step) {
        in(name, () -> {
            step.run();
            return null;
        });
    }

    /** A started child of the current span, for a step that doesn't fit a lambda; the caller ends it. */
    Span start(String name) {
        return tracer.nextSpan().name(name).start();
    }
}
