package com.pessimisticit.scarcity.world.model.mob;

/** On the side of the {@code goblin} faction ({@code /factions.json}). */
public interface Goblinkin extends FactionMember {

    @Override
    default String factionName() {
        return "goblin";
    }
}
