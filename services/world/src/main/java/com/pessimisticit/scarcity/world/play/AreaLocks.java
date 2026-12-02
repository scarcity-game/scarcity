package com.pessimisticit.scarcity.world.play;

import com.pessimisticit.scarcity.observability.Spans;
import com.pessimisticit.scarcity.world.db.AreaHead;
import com.pessimisticit.scarcity.world.db.AreaLock;
import java.time.Clock;
import org.springframework.stereotype.Component;

/** {@link AreaLock#begin} at the clock's now, in a {@code world.advance.lock} span (#592). */
@Component
class AreaLocks {

    private final AreaLock areaLock;
    private final Clock clock;
    private final Spans spans;

    AreaLocks(AreaLock areaLock, Clock clock, Spans spans) {
        this.areaLock = areaLock;
        this.clock = clock;
        this.spans = spans;
    }

    /** Locks {@code areaId} for this transaction: its head, with the advance's wall time. */
    AreaHead begin(String areaId) {
        return spans.in("world.advance.lock", () -> areaLock.begin(areaId, clock.instant()));
    }
}
