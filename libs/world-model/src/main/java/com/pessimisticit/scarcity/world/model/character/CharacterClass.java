package com.pessimisticit.scarcity.world.model.character;

import java.util.List;
import java.util.Map;

/**
 * A character's class (docs/resources.md, "Characters"): how it grows and what it knows at the start. One class each
 * in {@code libs/codex}, listed by the game's {@link com.pessimisticit.scarcity.world.model.Content}.
 */
public interface CharacterClass {

    /** Its name, the character's {@code characterClass}. */
    String name();

    /** The hp each new character level adds ({@code hpPerLevel}), before it is varied. */
    double hpPerLevel();

    /** The skills a character of it has discovered at the start, each at its level, in order. */
    Map<String, Double> skills();

    /** The unspent skill points it starts with. */
    int skillPoints();

    /** The actions a character of it can take, before what its items offer. */
    List<String> actions();
}
