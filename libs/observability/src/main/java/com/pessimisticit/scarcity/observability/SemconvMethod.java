package com.pessimisticit.scarcity.observability;

import java.util.Set;

/** A request's HTTP method as semconv reports it; {@code name} may be null. */
record SemconvMethod(String name) {

    /** The methods semconv knows; anything else is reported as {@code _OTHER}. */
    private static final Set<String> KNOWN = Set.of(
            "CONNECT", "DELETE", "GET", "HEAD", "OPTIONS", "PATCH", "POST", "PUT", "TRACE");

    /** Value of {@code http.request.method}. */
    String attribute() {
        return known() ? name : "_OTHER";
    }

    /** The method part of a span name: the method, or {@code HTTP} when it isn't a known one. */
    String spanName() {
        return known() ? name : "HTTP";
    }

    private boolean known() {
        return name != null && KNOWN.contains(name);
    }
}
