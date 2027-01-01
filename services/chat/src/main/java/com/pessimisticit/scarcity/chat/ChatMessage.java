package com.pessimisticit.scarcity.chat;

import java.time.Instant;

/** A message as docs/chat.md has it. Its text never goes in a log line, so {@code toString} leaves it out. */
public record ChatMessage(long id, String username, String text, Instant sentAt) {

    @Override
    public String toString() {
        return "ChatMessage[id=" + id + "]";
    }
}
