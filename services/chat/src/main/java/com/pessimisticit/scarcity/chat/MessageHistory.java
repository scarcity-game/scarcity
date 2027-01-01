package com.pessimisticit.scarcity.chat;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.time.Instant;
import java.util.List;

/** Every revision of a message's text, oldest first; {@code deletedAt} only if it is deleted. */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record MessageHistory(List<Revision> revisions, Instant deletedAt) {
}
