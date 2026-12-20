package com.pessimisticit.scarcity.world.model.character;

import com.pessimisticit.scarcity.world.model.rules.Kit;
import java.util.List;

/**
 * A character's background (docs/resources.md, "Characters"): what it brings. One class each in {@code libs/codex},
 * listed by the game's {@link com.pessimisticit.scarcity.world.model.Content}.
 */
public interface Background {

    /** Its name, the character's {@code background}. */
    String name();

    /** The gear a character of it starts with, drawn as a mob's kit is ({@link Kit#draw}). */
    List<Kit> kit();
}
