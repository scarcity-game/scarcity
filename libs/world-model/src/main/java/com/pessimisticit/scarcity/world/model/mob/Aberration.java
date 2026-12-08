package com.pessimisticit.scarcity.world.model.mob;

/** On the side of the {@code aberration} faction ({@code /factions.json}). */
public interface Aberration extends FactionMember {

    @Override
    default String factionName() {
        return "aberration";
    }
}
