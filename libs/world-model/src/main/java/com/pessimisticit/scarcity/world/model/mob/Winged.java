package com.pessimisticit.scarcity.world.model.mob;

/** On the side of the {@code winged} faction ({@code /factions.json}). */
public interface Winged extends FactionMember {

    @Override
    default String factionName() {
        return "winged";
    }
}
