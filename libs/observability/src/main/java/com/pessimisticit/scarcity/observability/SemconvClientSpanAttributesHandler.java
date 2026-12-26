package com.pessimisticit.scarcity.observability;

import org.springframework.http.client.observation.ClientRequestObservationContext;

/** {@link TypedSpanAttributesHandler} on HTTP client spans: the response status and the server's port. */
public class SemconvClientSpanAttributesHandler extends TypedSpanAttributesHandler<ClientRequestObservationContext> {

    public SemconvClientSpanAttributesHandler() {
        super(ClientRequestObservationContext.class);
    }

    @Override
    Integer status(ClientRequestObservationContext context) {
        return SemconvClientRequestObservationConvention.statusCode(context);
    }

    @Override
    int port(ClientRequestObservationContext context) {
        return context.getCarrier() == null ? -1 : new RequestUrl(context.getCarrier().getURI()).port();
    }
}
