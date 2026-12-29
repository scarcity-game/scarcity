package com.pessimisticit.scarcity.world.db;

import com.pessimisticit.scarcity.resourcemodel.ResourceStore;
import com.pessimisticit.scarcity.world.model.Factions;
import com.pessimisticit.scarcity.world.model.Game;

/** The faction relations an area is advanced under (docs/creatures.md, "Factions"): its game's. */
final class GameRelations {

    private final ResourceStore resourceStore;

    GameRelations(ResourceStore resourceStore) {
        this.resourceStore = resourceStore;
    }

    /**
     * The relations of the game that holds {@code areaId} ({@code Game.relations()}); the standard ones if it can't be
     * read.
     */
    Factions of(String areaId) {
        return resourceStore.parentOf(areaId).flatMap(id -> resourceStore.get(id, Game.class))
                .map(Game::relations)
                .orElse(Factions.standard());
    }
}
