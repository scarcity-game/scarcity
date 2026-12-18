package com.pessimisticit.scarcity.codex.mob;

import com.pessimisticit.scarcity.world.model.mob.FactionMember;

/** On the side of the {@code goblin} faction ({@code /factions.json}). */
public interface Goblinkin extends FactionMember {

    @Override
    default String factionName() {
        return "goblin";
    }
}
