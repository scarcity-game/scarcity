package com.pessimisticit.scarcity.world.games;

import com.pessimisticit.scarcity.resourcemodel.ResourceStore;
import com.pessimisticit.scarcity.world.areas.GenerationLog;
import com.pessimisticit.scarcity.world.model.Resource;
import com.pessimisticit.scarcity.world.play.AreaAdvance;
import com.pessimisticit.scarcity.world.seed.DungeonStart;
import com.pessimisticit.scarcity.world.seed.Inhabitant;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Stores a new game as it starts, in one transaction: every resource, its area's log begun with how it was made, and
 * its queue offered.
 */
@Component
class GameStore {

    private final ResourceStore resourceStore;
    private final GenerationLog generationLog;
    private final AreaAdvance areaAdvance;
    private final TransactionTemplate tx;

    GameStore(ResourceStore resourceStore, GenerationLog generationLog, AreaAdvance areaAdvance,
            TransactionTemplate tx) {
        this.resourceStore = resourceStore;
        this.generationLog = generationLog;
        this.areaAdvance = areaAdvance;
        this.tx = tx;
    }

    /** Stores a descent. */
    void dungeon(DungeonStart dungeonStart) {
        String gameId = dungeonStart.game().id();
        String areaId = dungeonStart.area().id();
        Inhabitant traveller = dungeonStart.traveller();
        tx.executeWithoutResult(_ -> {
            resourceStore.create(dungeonStart.game(), null);
            resourceStore.create(dungeonStart.area(), gameId);
            List<Resource> children = new ArrayList<>(dungeonStart.stairs());
            children.add(traveller.creature());
            dungeonStart.mobs().forEach(mob -> children.add(mob.creature()));
            children.addAll(dungeonStart.walls());
            children.addAll(dungeonStart.generatedArea().cells());
            dungeonStart.finds().forEach(find -> children.add(find.stash()));
            children.addAll(dungeonStart.scenery());
            resourceStore.applyChildren(areaId, children, List.of(), null);
            traveller.storeItems(resourceStore);
            dungeonStart.mobs().forEach(mob -> mob.storeItems(resourceStore));
            dungeonStart.finds().forEach(find -> find.storeItems(resourceStore));
            generationLog.start(areaId, dungeonStart.generatedArea());
            areaAdvance.refreshQueue(areaId);
        });
    }
}
