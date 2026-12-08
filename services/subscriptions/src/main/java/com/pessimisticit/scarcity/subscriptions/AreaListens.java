package com.pessimisticit.scarcity.subscriptions;

import com.pessimisticit.scarcity.resourcemodel.ChangeSubscriber;
import java.time.Duration;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import org.springframework.stereotype.Component;

/** Starts and stops an {@link Area}'s batches (its channel's LISTEN, #378) for {@link AreaRegistry}. */
@Component
class AreaListens {

    /** How long a first subscriber waits for its area's LISTEN (it waits through a reconnect of the connection). */
    static final Duration TIMEOUT = Duration.ofSeconds(10);

    private final ChangeSubscriber changeSubscriber;

    AreaListens(ChangeSubscriber changeSubscriber) {
        this.changeSubscriber = changeSubscriber;
    }

    /**
     * Caller holds {@code area}'s load lock. Once per area: blocks until its batches are received; throws if that
     * takes over {@link #TIMEOUT} (the listen still counts, and {@link #release} undoes it).
     */
    void listen(Area area) {
        synchronized (area) {
            if (area.listened) {
                return;
            }
            area.listened = true;
        }
        String areaId = area.id;
        try {
            changeSubscriber.listen(areaId).get(TIMEOUT.toMillis(), TimeUnit.MILLISECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("interrupted while listening on " + areaId, e);
        } catch (ExecutionException | TimeoutException e) {
            throw new IllegalStateException("could not listen on " + areaId + " in " + TIMEOUT, e);
        }
    }

    /** Caller holds {@code area}'s monitor (it is retired). Undoes its {@link #listen}, if it made one. */
    void release(Area area) {
        if (area.listened) {
            area.listened = false;
            changeSubscriber.unlisten(area.id);
        }
    }
}
