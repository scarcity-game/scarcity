package com.pessimisticit.scarcity.chat;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.time.Instant;

/**
 * A message as docs/chat.md has it: no {@code text} once deleted. Its text never goes in a log line, so
 * {@code toString} leaves it out.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record ChatMessage(long id, int revision, String speaker, String text, Instant sentAt, Instant editedAt,
        Instant deletedAt) {

    @Override
    public String toString() {
        return "ChatMessage[id=" + id + ", revision=" + revision + "]";
    }
}
