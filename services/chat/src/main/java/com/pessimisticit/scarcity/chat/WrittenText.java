package com.pessimisticit.scarcity.chat;

import java.time.Instant;

/** One text a message has had. {@code toString} leaves the text out, as {@link ChatMessage}'s does. */
public record WrittenText(String text, Instant writtenAt) {

    @Override
    public String toString() {
        return "WrittenText[writtenAt=" + writtenAt + "]";
    }
}
