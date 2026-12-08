package com.pessimisticit.scarcity.world.model.mob;

/** On the side of the {@code reptile} faction ({@code /factions.json}). */
public interface Reptile extends FactionMember {

    @Override
    default String factionName() {
        return "reptile";
    }
}
