package com.pessimisticit.scarcity.codex.mob;

import com.pessimisticit.scarcity.world.model.mob.FactionMember;

/** On the side of the {@code vermin} faction ({@code /factions.json}). */
public interface Vermin extends FactionMember {

    @Override
    default String factionName() {
        return "vermin";
    }
}
