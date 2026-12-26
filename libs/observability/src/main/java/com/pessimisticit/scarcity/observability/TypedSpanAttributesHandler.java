package com.pessimisticit.scarcity.observability;

import io.micrometer.observation.Observation;
import io.micrometer.observation.ObservationHandler;
import io.micrometer.tracing.Span;
import io.micrometer.tracing.handler.TracingObservationHandler.TracingContext;

/**
 * Sets the integer-typed semconv attributes, {@code http.response.status_code} and
 * {@code server.port}, on the open span of an HTTP observation.
 *
 * <p>Micrometer key-values are strings, and the tracing handler copies them onto the span
 * as string attributes. TraceQL compares types strictly, so
 * {@code {span.http.response.status_code = 401}} only matches an int attribute. The
 * handlers tag the span directly with {@link Span#tag(String, long)}, which the OTel
 * bridge turns into a LONG attribute.
 *
 * <p>Ordering: Boot registers the (uncategorised) handlers after its tracing and metrics
 * handler groups, and Micrometer calls {@code onStop} in reverse registration order, so
 * they run while the span is still open, before the tracing handler ends it. Without
 * tracing (no span in the context) they do nothing. They never touch metrics.
 */
abstract class TypedSpanAttributesHandler<C extends Observation.Context> implements ObservationHandler<C> {

    private final Class<C> contextType;

    TypedSpanAttributesHandler(Class<C> contextType) {
        this.contextType = contextType;
    }

    /** The response's status, or null. */
    abstract Integer status(C context);

    /** The server's port, or -1. */
    abstract int port(C context);

    @Override
    public boolean supportsContext(Observation.Context context) {
        return contextType.isInstance(context);
    }

    /** Tags the status and the port where they are known (positive). */
    @Override
    public void onStop(C context) {
        Span span = span(context);
        if (span == null) {
            return;
        }
        Integer status = status(context);
        if (status != null && status > 0) {
            span.tag("http.response.status_code", (long) status);
        }
        int port = port(context);
        if (port > 0) {
            span.tag("server.port", (long) port);
        }
    }

    /**
     * The open span, or null. The tracing handler owns its TracingContext, so it isn't held
     * in a local here (PMD's CloseResource).
     */
    private Span span(C context) {
        return context.get(TracingContext.class) == null ? null
                : context.<TracingContext>get(TracingContext.class).getSpan();
    }
}
