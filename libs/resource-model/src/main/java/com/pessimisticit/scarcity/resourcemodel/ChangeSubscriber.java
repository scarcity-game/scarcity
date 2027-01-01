package com.pessimisticit.scarcity.resourcemodel;

import java.time.Duration;
import java.util.concurrent.CompletableFuture;

/**
 * Receives what any service on the same database commits: the batches of the areas it {@link #listen}s to
 * (docs/resources.md, "Change notifications"), and the payloads of the named channels it
 * {@link #subscribe}s to.
 */
public interface ChangeSubscriber {
    /** {@code listener} gets every batch of the areas listened to. */
    void addListener(ChangeListener listener);

    /**
     * Starts receiving {@code areaId}'s batches; counted, so each call needs its {@link #unlisten}. The future
     * completes once {@code LISTEN} is in effect: a batch committed after that is received (load the area after
     * it, so nothing falls between). It never fails; while the connection is down it waits for the reconnect.
     */
    CompletableFuture<Void> listen(String areaId);

    /**
     * Gives {@code listener} every payload of the named channel {@code channel}, as sent, for as long as this
     * subscriber lives. It runs on the LISTEN thread, so it must not block. The future completes as
     * {@link #listen}'s does.
     *
     * @throws IllegalArgumentException for an area's channel
     */
    CompletableFuture<Void> subscribe(Channel channel, PayloadListener listener);

    /** Undoes one {@link #listen} of {@code areaId}; the last one stops its batches. */
    void unlisten(String areaId);

    void start();

    void stop();

    /**
     * True while the subscriber currently holds a working LISTEN connection and is receiving
     * changes. False before start, after stop/close, and while reconnecting.
     */
    boolean isListening();

    /** Blocks until LISTEN is active (true) or the timeout elapses (false). Default: always ready. */
    default boolean awaitListening(Duration timeout) throws InterruptedException {
        return true;
    }
}
