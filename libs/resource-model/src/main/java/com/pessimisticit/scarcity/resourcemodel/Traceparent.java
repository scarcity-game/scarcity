package com.pessimisticit.scarcity.resourcemodel;

import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** A W3C {@code traceparent} of version {@code 00}: the trace and the span a consumer is a child of. */
record Traceparent(String traceId, String spanId) {

    private static final Pattern FORMAT = Pattern.compile("00-([0-9a-f]{32})-([0-9a-f]{16})-([0-9a-f]{2})");

    /** Empty when {@code text} is null or malformed; its flags are not kept. */
    static Optional<Traceparent> parse(String text) {
        Matcher matcher = text == null ? null : FORMAT.matcher(text);
        return matcher != null && matcher.matches()
                ? Optional.of(new Traceparent(matcher.group(1), matcher.group(2)))
                : Optional.empty();
    }

    /** {@code 00-<traceId>-<spanId>-01}: always marked sampled. */
    String format() {
        return "00-" + traceId + "-" + spanId + "-01";
    }
}
