package com.pessimisticit.scarcity.chat;

import java.time.Instant;

/** A message's text as of one revision. {@code toString} leaves the text out, as {@link ChatMessage}'s does. */
public record Revision(int revision, String text, Instant writtenAt) {

    @Override
    public String toString() {
        return "Revision[revision=" + revision + ", writtenAt=" + writtenAt + "]";
    }
}
