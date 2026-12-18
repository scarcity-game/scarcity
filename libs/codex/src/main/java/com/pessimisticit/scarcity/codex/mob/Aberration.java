package com.pessimisticit.scarcity.codex.mob;

import com.pessimisticit.scarcity.world.model.mob.FactionMember;

/** On the side of the {@code aberration} faction ({@code /factions.json}). */
public interface Aberration extends FactionMember {

    @Override
    default String factionName() {
        return "aberration";
    }
}
