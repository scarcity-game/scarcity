package com.pessimisticit.scarcity.codex.mob;

import com.pessimisticit.scarcity.world.model.mob.FactionMember;

/** On the side of the {@code undead} faction ({@code /factions.json}). */
public interface Undead extends FactionMember {

    @Override
    default String factionName() {
        return "undead";
    }
}
