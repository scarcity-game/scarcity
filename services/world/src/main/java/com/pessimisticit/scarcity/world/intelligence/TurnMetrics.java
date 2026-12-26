package com.pessimisticit.scarcity.world.intelligence;

import com.pessimisticit.scarcity.world.db.TurnOutbox;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import java.time.Clock;
import java.time.Duration;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;

/**
 * The dispatcher's metrics: per registered principal, the turns owed and how long the oldest has waited, as the last
 * poll found them; the turns dispatched, by outcome; and the turns that got stuck.
 */
class TurnMetrics {

    private final MeterRegistry meters;
    private final Clock clock;
    private final AtomicReference<Map<String, TurnOutbox.Waiting>> waiting;

    TurnMetrics(MeterRegistry meters, Clock clock, IntelligenceProperties intelligenceProperties) {
        this.meters = meters;
        this.clock = clock;
        this.waiting = new AtomicReference<>(Map.of());
        for (String principal : intelligenceProperties.services().keySet()) {
            Gauge.builder("world.turns.waiting", waiting, waitingRef -> turns(waitingRef.get(), principal))
                    .description("turns owed to an intelligence service").tag("principal", principal)
                    .register(meters);
            Gauge.builder("world.turns.oldest", waiting, waitingRef -> oldestSeconds(waitingRef.get(), principal))
                    .description("seconds the oldest turn owed to an intelligence service has waited")
                    .baseUnit("seconds").tag("principal", principal).register(meters);
            // Registered at 0, so that the first stuck turn is an increase.
            stuckCounter(principal);
        }
    }

    /** The turns waiting now, per principal. */
    void waiting(Map<String, TurnOutbox.Waiting> now) {
        waiting.set(now);
    }

    void dispatched(TurnOutbox.Due due, String outcome) {
        Counter.builder("world.turns.dispatched").description("turns dispatched to intelligence services")
                .tag("principal", due.principal()).tag("outcome", outcome).register(meters).increment();
    }

    /** One reason refused this turn's answers again and again. */
    void stuck(TurnOutbox.Due due) {
        stuckCounter(due.principal()).increment();
    }

    private Counter stuckCounter(String principal) {
        return Counter.builder("world.turns.stuck")
                .description("turns whose answers were refused again and again for one reason: a bug")
                .tag("principal", principal).register(meters);
    }

    private static double turns(Map<String, TurnOutbox.Waiting> waitingMap, String principal) {
        TurnOutbox.Waiting of = waitingMap.get(principal);
        return of == null ? 0 : of.turns();
    }

    private double oldestSeconds(Map<String, TurnOutbox.Waiting> waitingMap, String principal) {
        TurnOutbox.Waiting of = waitingMap.get(principal);
        return of == null ? 0 : Duration.between(of.oldest(), clock.instant()).toMillis() / 1000.0;
    }
}
