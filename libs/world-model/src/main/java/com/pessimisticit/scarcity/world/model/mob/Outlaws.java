package com.pessimisticit.scarcity.world.model.mob;

/** On the side of the {@code outlaw} faction ({@code /factions.json}). */
public interface Outlaws extends FactionMember {

    @Override
    default String factionName() {
        return "outlaw";
    }
}
