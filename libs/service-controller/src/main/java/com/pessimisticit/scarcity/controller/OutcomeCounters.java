package com.pessimisticit.scarcity.controller;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import java.time.Clock;
import java.time.Instant;
import java.util.EnumMap;
import java.util.Map;
import java.util.Optional;

/**
 * {@code <principal>.intents{outcome}}: the turns of a controller, by how they ended, and when world last
 * accepted one.
 */
public final class OutcomeCounters {

    private final Map<Outcome, Counter> counters;

    private final Clock clock;
    private volatile Instant lastAccepted;

    public OutcomeCounters(String principal, MeterRegistry meters, Clock clock) {
        this.clock = clock;
        this.counters = new EnumMap<>(Outcome.class);
        for (Outcome outcome : Outcome.values()) {
            counters.put(outcome, Counter.builder(principal + ".intents")
                    .description("the controller's turns, by how they ended")
                    .tag("outcome", outcome.tag())
                    .register(meters));
        }
    }

    void count(Outcome outcome) {
        counters.get(outcome).increment();
        if (outcome == Outcome.OK || outcome == Outcome.FALLBACK) {
            lastAccepted = clock.instant();
        }
    }

    /** When world last accepted an intent; empty before the first. */
    Optional<Instant> lastAccepted() {
        return Optional.ofNullable(lastAccepted);
    }
}
