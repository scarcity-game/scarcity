package com.pessimisticit.scarcity.resourcemodel;

import io.micrometer.tracing.Span;
import io.micrometer.tracing.TraceContext;
import io.micrometer.tracing.Tracer;
import java.util.concurrent.Callable;

/**
 * Carries a trace through change batches. The only class that touches micrometer-tracing (an optional
 * dependency). Never load it unless {@code io.micrometer.tracing.Tracer} is on the classpath.
 */
public final class BatchTracing implements TraceparentSource {

    private final Tracer tracer;

    public BatchTracing(Tracer tracer) {
        this.tracer = tracer;
    }

    /** The traceparent of the current span; null when there is none. */
    @Override
    public String current() {
        Span span = tracer.currentSpan();
        if (span == null) {
            return null;
        }
        TraceContext ctx = span.context();
        return new Traceparent(ctx.traceId(), ctx.spanId()).format();
    }

    /**
     * Runs {@code work} inside a new span named {@code name} that is a child of the batch's
     * traceparent (or a root span if absent or malformed), so a consumer continues the trace.
     */
    public <T> T inChildSpan(ChangeBatch batch, String name, Callable<T> work) throws Exception {
        Span.Builder builder = tracer.spanBuilder().name(name);
        Traceparent.parse(batch.traceparent()).ifPresent(parent -> builder.setParent(tracer.traceContextBuilder()
                .traceId(parent.traceId()).spanId(parent.spanId()).sampled(true).build()));
        Span span = builder.start();
        try (Tracer.SpanInScope ignored = tracer.withSpan(span)) {
            return work.call();
        } catch (Exception e) {
            span.error(e);
            throw e;
        } finally {
            span.end();
        }
    }
}
