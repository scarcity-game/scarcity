package com.pessimisticit.scarcity.observability;

import org.springframework.http.server.observation.ServerRequestObservationContext;

/** {@link TypedSpanAttributesHandler} on HTTP server spans: the response status and the local port. */
public class SemconvServerSpanAttributesHandler extends TypedSpanAttributesHandler<ServerRequestObservationContext> {

    public SemconvServerSpanAttributesHandler() {
        super(ServerRequestObservationContext.class);
    }

    @Override
    Integer status(ServerRequestObservationContext context) {
        return context.getResponse() == null ? null : context.getResponse().getStatus();
    }

    @Override
    int port(ServerRequestObservationContext context) {
        return context.getCarrier().getServerPort();
    }
}
