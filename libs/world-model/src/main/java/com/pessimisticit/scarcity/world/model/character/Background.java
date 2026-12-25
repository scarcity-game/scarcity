package com.pessimisticit.scarcity.world.model.character;

import com.pessimisticit.scarcity.world.model.rules.Kit;
import java.util.List;
import java.util.Map;

/**
 * A character's background (docs/creatures.md, "Characters"): what it starts with, its skills and gear, and nothing
 * after; how it grows is its race's and class's. One class each in {@code libs/codex}, listed by the game's
 * {@link com.pessimisticit.scarcity.world.model.Content}.
 */
public interface Background {

    /** Its name, the character's {@code background}. */
    String name();

    /** The skills a character of it has discovered at the start, each at its level (>= 0), in order. */
    Map<String, Double> skills();

    /**
     * What a character of it starts with, drawn as a mob's kit is ({@link Kit#draw}). Every background has something,
     * generally a potion of healing among it: the first floor is hard on the unprepared.
     */
    List<Kit> kit();
}
