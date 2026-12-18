package com.pessimisticit.scarcity.codex.mob;

import com.pessimisticit.scarcity.world.model.mob.FactionMember;

/** On the side of the {@code reptile} faction ({@code /factions.json}). */
public interface Reptile extends FactionMember {

    @Override
    default String factionName() {
        return "reptile";
    }
}
