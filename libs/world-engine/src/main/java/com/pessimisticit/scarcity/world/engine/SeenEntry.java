package com.pessimisticit.scarcity.world.engine;

import tools.jackson.databind.node.ObjectNode;

/**
 * A log entry as the player's character perceived it (docs/log.md, "What a player reads").
 *
 * @param seq the entry's
 * @param body its body, its {@code changes} those of the view
 */
public record SeenEntry(long seq, ObjectNode body) {
}
