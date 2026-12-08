package com.pessimisticit.scarcity.world.model.mob;

/** On the side of the {@code demon} faction ({@code /factions.json}). */
public interface Demonic extends FactionMember {

    @Override
    default String factionName() {
        return "demon";
    }
}
