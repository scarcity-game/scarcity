package com.pessimisticit.scarcity.world.model.mob;

/** On the side of the {@code vermin} faction ({@code /factions.json}). */
public interface Vermin extends FactionMember {

    @Override
    default String factionName() {
        return "vermin";
    }
}
