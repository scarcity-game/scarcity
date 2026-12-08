package com.pessimisticit.scarcity.world.model.mob;

/** On the side of the {@code giant} faction ({@code /factions.json}). */
public interface Giantkin extends FactionMember {

    @Override
    default String factionName() {
        return "giant";
    }
}
