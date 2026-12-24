package com.pessimisticit.scarcity.world.model.rules;

import java.util.Objects;

/**
 * How a log entry reads among the player's messages (docs/log.md, "Messages"): its {@link MessageType}, which names
 * its category, and its {@code level}, how much it matters, from {@link #MIN_LEVEL} to {@link #MAX_LEVEL}. Each
 * action and effect type declares its own; the engine copies it into the entries it writes.
 */
public record LogTag(MessageType type, int level) {

    public static final int MIN_LEVEL = 0;
    public static final int MAX_LEVEL = 11;
    /** The level of an {@code action-progress} and an {@code action-end} entry, whatever the action. */
    public static final int ROUTINE_LEVEL = 1;

    public LogTag {
        Objects.requireNonNull(type, "type");
        if (level < MIN_LEVEL || level > MAX_LEVEL) {
            throw new IllegalArgumentException("level: " + level + " is not in [" + MIN_LEVEL + ", " + MAX_LEVEL + "]");
        }
    }

    /**
     * The tag of an {@code action-progress} or {@code action-end} entry of an action with this tag: its start and its
     * effects are what tell the reader something.
     */
    public LogTag routine() {
        return new LogTag(type, ROUTINE_LEVEL);
    }
}
