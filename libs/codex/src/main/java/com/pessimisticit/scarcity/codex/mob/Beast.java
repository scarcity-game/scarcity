package com.pessimisticit.scarcity.codex.mob;

import com.pessimisticit.scarcity.world.model.mob.FactionMember;

/** On the side of the {@code beast} faction ({@code /factions.json}). */
public interface Beast extends FactionMember {

    @Override
    default String factionName() {
        return "beast";
    }
}
