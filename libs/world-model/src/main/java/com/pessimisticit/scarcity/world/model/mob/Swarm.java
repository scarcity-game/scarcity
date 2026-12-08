package com.pessimisticit.scarcity.world.model.mob;

/** On the side of the {@code swarm} faction ({@code /factions.json}). */
public interface Swarm extends FactionMember {

    @Override
    default String factionName() {
        return "swarm";
    }
}
