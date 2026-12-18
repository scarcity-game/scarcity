package com.pessimisticit.scarcity.codex.mob;

import com.pessimisticit.scarcity.world.model.mob.FactionMember;

/** On the side of the {@code giant} faction ({@code /factions.json}). */
public interface Giantkin extends FactionMember {

    @Override
    default String factionName() {
        return "giant";
    }
}
