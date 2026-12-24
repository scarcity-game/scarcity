package com.pessimisticit.scarcity.world.model;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;

/**
 * What a mob remembers (docs/actions.md, "Memory"). world keeps it, apart from the resources clients read, and sends
 * it with each of the mob's turns.
 *
 * @param lastSeen the creatures it is hostile to, where it last perceived each; latest first, at most {@link #MAX_SEEN}
 */
public record Memory(@JsonProperty(required = true) List<LastSeen> lastSeen) {

    /** The most creatures it remembers; it forgets the ones seen longest ago. */
    public static final int MAX_SEEN = 16;

    /** Nothing remembered. */
    public static final Memory NONE = new Memory(List.of());

    public Memory {
        lastSeen = List.copyOf(Check.required(lastSeen, "lastSeen"));
    }
}
