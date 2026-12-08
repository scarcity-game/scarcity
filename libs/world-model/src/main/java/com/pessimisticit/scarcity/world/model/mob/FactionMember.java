package com.pessimisticit.scarcity.world.model.mob;

/**
 * The faction level of a mob class: whose side it is on. A faction spans categories (the goblin is a
 * {@link Humanoid}, the kobold a {@link Smallfolk}, both {@link Goblinkin}), so it is an interface, not a class.
 */
public interface FactionMember {

    /** The faction's name in {@code /factions.json}. */
    String factionName();
}
