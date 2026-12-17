package com.pessimisticit.scarcity.world.db;

import com.pessimisticit.scarcity.resourcemodel.ResourceStore;
import com.pessimisticit.scarcity.world.model.Faction;
import com.pessimisticit.scarcity.world.model.Factions;
import com.pessimisticit.scarcity.world.model.Game;
import java.util.Map;

/** The faction relations an area is advanced under (docs/resources.md, "Factions"): its game's. */
final class GameRelations {

    private final ResourceStore resourceStore;

    GameRelations(ResourceStore resourceStore) {
        this.resourceStore = resourceStore;
    }

    /** The relations of the game that holds {@code areaId} ({@code Game.relations()}); the standard ones if it can't be read. */
    Map<String, Faction> of(String areaId) {
        return resourceStore.parentOf(areaId).flatMap(resourceStore::get)
                .filter(Game.class::isInstance).map(resource -> ((Game) resource).relations())
                .orElse(Factions.standard());
    }
}
