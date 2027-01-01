package com.pessimisticit.scarcity.chat;

/** The text can't be sent. The message says why, without quoting it. */
public class InvalidTextException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    InvalidTextException(String reason) {
        super(reason);
    }
}
