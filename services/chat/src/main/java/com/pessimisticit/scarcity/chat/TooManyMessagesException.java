package com.pessimisticit.scarcity.chat;

import java.time.Duration;

/** The sender is over the limit, until {@link #retryAfter} has passed. */
public class TooManyMessagesException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    private final Duration retryAfter;

    TooManyMessagesException(Duration retryAfter) {
        super("too many messages");
        this.retryAfter = retryAfter;
    }

    Duration retryAfter() {
        return retryAfter;
    }
}
