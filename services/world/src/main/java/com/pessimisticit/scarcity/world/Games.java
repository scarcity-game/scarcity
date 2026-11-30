package com.pessimisticit.scarcity.world;

import com.pessimisticit.scarcity.resourcemodel.ResourceStore;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Owner;
import com.pessimisticit.scarcity.world.seed.ArenaGame;
import com.pessimisticit.scarcity.world.seed.DiveGame;
import java.util.List;
import java.util.random.RandomGenerator;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Makes new games from a profile (#455, docs/resources.md, "New games"), in one transaction: every
 * resource, the area's log begun with how it was made, and its queue offered, as at a seed.
 */
@Component
class Games {

    /** A made game: its id, its one area's, and the caller's entity in it. */
    record Made(String game, String area, String entity) {
    }

    private final ResourceStore resourceStore;
    private final LevelLog levelLog;
    private final AreaAdvance areaAdvance;
    private final RandomGenerator rng;
    private final WorldBuildProperties worldBuildProperties;
    private final LevelMaker levelMaker;
    private final TransactionTemplate tx;

    Games(ResourceStore resourceStore, LevelLog levelLog, AreaAdvance areaAdvance, RandomGenerator rng,
            WorldBuildProperties worldBuildProperties, LevelMaker levelMaker, TransactionTemplate tx) {
        this.levelMaker = levelMaker;
        this.resourceStore = resourceStore;
        this.levelLog = levelLog;
        this.areaAdvance = areaAdvance;
        this.rng = rng;
        this.worldBuildProperties = worldBuildProperties;
        this.tx = tx;
    }

    /** An arena made and watched by {@code owner}. */
    Made arena(ArenaGame.Options options, Owner owner) {
        ArenaGame.Arena arena = ArenaGame.make(options, owner, rng, worldBuildProperties.sha());
        String gameId = arena.game().id();
        String areaId = arena.area().id();
        tx.executeWithoutResult(s -> {
            resourceStore.create(arena.game(), null);
            resourceStore.create(arena.area(), gameId);
            for (Entity entity : arena.walls()) {
                resourceStore.create(entity, areaId);
            }
            for (Entity entity : arena.dens()) {
                resourceStore.create(entity, areaId);
            }
            resourceStore.create(arena.spectator(), areaId);
            levelLog.start(areaId, arena.generation(), arena.draws());
            areaAdvance.refreshQueue(areaId);
        });
        return new Made(gameId, areaId, arena.spectator().id());
    }

    /**
     * A dive game owned by {@code owner} (#504): depth 0 made as a crossing makes a level, the diver up for the
     * {@code diver} service, and a reload published for the area so the turn feed hands the diver its first turn.
     * {@code entity} is the diver: the owner plays nothing in it.
     */
    Made dive(Owner owner) {
        DiveGame.Dive dive = DiveGame.make(owner, levelMaker.make(0), rng, worldBuildProperties.sha());
        String gameId = dive.game().id();
        String areaId = dive.area().id();
        tx.executeWithoutResult(s -> {
            resourceStore.create(dive.game(), null);
            resourceStore.create(dive.area(), gameId);
            for (Entity entity : List.of(dive.stairsUp(), dive.stairsDown(), dive.diver(), dive.mouse())) {
                resourceStore.create(entity, areaId);
            }
            for (Entity wall : dive.walls()) {
                resourceStore.create(wall, areaId);
            }
            dive.level().cells().forEach(cell -> resourceStore.create(cell, areaId));
            levelMaker.begin(areaId, dive.level());
            areaAdvance.refreshQueue(areaId);
            areaAdvance.announce(areaId);
        });
        return new Made(gameId, areaId, dive.diver().id());
    }
}
