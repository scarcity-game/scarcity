package com.pessimisticit.scarcity.world.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;

/**
 * What a mob remembers (docs/actions.md, "Memory"). world keeps it, apart from the resources clients read, and sends
 * it with each of the mob's turns. Keys it doesn't know are ignored, so an older pod reads what a newer one saved.
 *
 * @param lastSeen the creatures it is hostile to, where it last perceived each; latest first, at most {@link #MAX_SEEN}
 * @param mind what its intelligence keeps in mind for it; null for nothing
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record Memory(@JsonProperty(required = true) List<LastSeen> lastSeen,
        @JsonInclude(JsonInclude.Include.NON_NULL) Mind mind) {

    /** The most creatures it remembers; it forgets the ones seen longest ago. */
    public static final int MAX_SEEN = 16;

    /** Nothing remembered. */
    public static final Memory NONE = new Memory(List.of(), null);

    public Memory {
        lastSeen = List.copyOf(Check.required(lastSeen, "lastSeen"));
    }

    /** The same, with {@code newMind} in mind; null: nothing. */
    public Memory withMind(Mind newMind) {
        return new Memory(lastSeen, newMind);
    }
}
