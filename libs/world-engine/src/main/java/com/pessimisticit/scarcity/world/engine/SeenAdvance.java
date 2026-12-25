package com.pessimisticit.scarcity.world.engine;

import java.util.List;

/**
 * An advance as a player's character perceived it.
 *
 * @param after the view it leaves
 * @param log the entries the character perceived, by seq
 */
public record SeenAdvance(SeenArea after, List<SeenEntry> log) {

    public SeenAdvance {
        log = List.copyOf(log);
    }
}
