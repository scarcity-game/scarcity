package com.pessimisticit.scarcity.world.model.character;

import java.util.Map;

/**
 * A character's class (docs/resources.md, "Characters"): how it grows, and so the role it leans to. It locks nothing:
 * a skill it isn't apt at still rises, more slowly. One class each in {@code libs/codex}, listed by the game's
 * {@link com.pessimisticit.scarcity.world.model.Content}.
 */
public interface CharacterClass {

    /** Its name, the character's {@code characterClass}. */
    String name();

    /** The hp each new character level adds ({@code hpPerLevel}), before it is varied. */
    double hpPerLevel();

    /**
     * Its aptitudes, skill name to the levels one skill point buys (> 0), in order; a skill not in it rises at 1.0.
     * The character's are these times its race's modifiers.
     */
    Map<String, Double> aptitudes();
}
