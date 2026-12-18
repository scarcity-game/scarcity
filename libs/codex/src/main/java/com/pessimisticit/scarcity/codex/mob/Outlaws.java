package com.pessimisticit.scarcity.codex.mob;

import com.pessimisticit.scarcity.world.model.mob.FactionMember;

/** On the side of the {@code outlaw} faction ({@code /factions.json}). */
public interface Outlaws extends FactionMember {

    @Override
    default String factionName() {
        return "outlaw";
    }
}
