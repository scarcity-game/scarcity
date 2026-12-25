package com.pessimisticit.scarcity.world.games;

import com.pessimisticit.scarcity.resourcemodel.ResourceStore;
import com.pessimisticit.scarcity.world.WorldBuildProperties;
import com.pessimisticit.scarcity.world.levels.LevelLog;
import com.pessimisticit.scarcity.world.levels.LevelMaker;
import com.pessimisticit.scarcity.world.model.Owner;
import com.pessimisticit.scarcity.world.model.Resource;
import com.pessimisticit.scarcity.world.model.character.Characters;
import com.pessimisticit.scarcity.world.play.AreaAdvance;
import com.pessimisticit.scarcity.world.seed.ArenaGame;
import com.pessimisticit.scarcity.world.seed.DescentGame;
import com.pessimisticit.scarcity.world.seed.DiveGame;
import com.pessimisticit.scarcity.world.seed.DungeonStart;
import com.pessimisticit.scarcity.world.seed.Inhabitant;
import com.pessimisticit.scarcity.world.seed.OrbiterGame;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.random.RandomGenerator;
import java.util.stream.Stream;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Makes new games from a profile (#455, docs/games.md, "New games"), in one transaction: every
 * resource, the area's log begun with how it was made, and its queue offered, as at a seed.
 */
@Component
public class Games {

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
    private final Characters characters;

    Games(ResourceStore resourceStore, LevelLog levelLog, AreaAdvance areaAdvance, RandomGenerator rng,
            WorldBuildProperties worldBuildProperties, LevelMaker levelMaker, TransactionTemplate tx,
            Characters characters) {
        this.characters = characters;
        this.levelMaker = levelMaker;
        this.resourceStore = resourceStore;
        this.levelLog = levelLog;
        this.areaAdvance = areaAdvance;
        this.rng = rng;
        this.worldBuildProperties = worldBuildProperties;
        this.tx = tx;
    }

    /**
     * An arena made by {@code owner}, who plays a character of their choice in it with its starting gear.
     *
     * @throws IllegalArgumentException if the options' character names a race, class or background there isn't
     */
    Made arena(ArenaGame.Options options, Owner owner) {
        ArenaGame.Arena arena = ArenaGame.make(options, owner, characters, rng, worldBuildProperties.sha());
        String gameId = arena.game().id();
        String areaId = arena.area().id();
        tx.executeWithoutResult(_ -> {
            resourceStore.create(arena.game(), null);
            resourceStore.create(arena.area(), gameId);
            List<Resource> children = new ArrayList<>(arena.walls());
            children.addAll(arena.dens());
            children.add(arena.character().player());
            children.add(arena.rack().stash());
            children.addAll(arena.cells());
            resourceStore.applyChildren(areaId, children, List.of(), null);
            resourceStore.applyChildren(arena.character().player().id(), List.<Resource>copyOf(arena.character().items()),
                    List.of(), null);
            arena.rack().storeItems(resourceStore);
            levelLog.start(areaId, arena.generation());
            areaAdvance.refreshQueue(areaId);
        });
        return new Made(gameId, areaId, arena.character().player().id());
    }

    /**
     * A dive game owned by {@code owner} (#504): depth 0 made as a crossing makes a level, the diver up for the
     * {@code diver} service, and a reload published for the area so the turn feed hands the diver its first turn.
     * {@code entity} is the diver: the owner plays nothing in it.
     */
    Made dive(Owner owner) {
        return begin(DiveGame.make(owner, levelMaker.make(0), rng, worldBuildProperties.sha()));
    }

    /**
     * A descent made by {@code owner} (#1508), who plays a character of their choice in it: depth 0 made as a crossing
     * makes a level, the character up on its stairs up with its starting gear.
     *
     * @throws IllegalArgumentException if the options' character names a race, class or background there isn't
     */
    Made descent(DescentGame.Options options, Owner owner) {
        return begin(new DescentGame(characters).make(options, owner, levelMaker.make(0), rng, worldBuildProperties.sha()));
    }

    /** Stores a dive or a descent as it starts, its area's log begun, and offers its first turn. */
    private Made begin(DungeonStart dungeonStart) {
        String gameId = dungeonStart.game().id();
        String areaId = dungeonStart.area().id();
        Inhabitant traveller = dungeonStart.traveller();
        tx.executeWithoutResult(_ -> {
            resourceStore.create(dungeonStart.game(), null);
            resourceStore.create(dungeonStart.area(), gameId);
            List<Resource> children = new ArrayList<>(
                    List.of(dungeonStart.stairsUp(), dungeonStart.stairsDown(), traveller.creature()));
            dungeonStart.mobs().forEach(mob -> children.add(mob.creature()));
            children.addAll(dungeonStart.walls());
            children.addAll(dungeonStart.level().cells());
            dungeonStart.finds().forEach(find -> children.add(find.stash()));
            resourceStore.applyChildren(areaId, children, List.of(), null);
            traveller.storeItems(resourceStore);
            dungeonStart.mobs().forEach(mob -> mob.storeItems(resourceStore));
            dungeonStart.finds().forEach(find -> find.storeItems(resourceStore));
            levelMaker.begin(areaId, dungeonStart.level());
            areaAdvance.refreshQueue(areaId);
            areaAdvance.announce(areaId);
        });
        return new Made(gameId, areaId, traveller.creature().id());
    }

    /**
     * An orbiter game owned by {@code owner} (#576): the test area's room with new ids, the orbiter up for the
     * {@code orbital} service, and a reload published for the area so the turn feed hands it its first turn.
     * {@code entity} is the orbiter: the owner plays nothing in it.
     */
    Made orbiter(Owner owner) {
        OrbiterGame.Orbiter orbiter = OrbiterGame.make(owner, rng, worldBuildProperties.sha());
        String gameId = orbiter.game().id();
        String areaId = orbiter.area().id();
        tx.executeWithoutResult(_ -> {
            resourceStore.create(orbiter.game(), null);
            resourceStore.create(orbiter.area(), gameId);
            List<Resource> children = Stream.of(Stream.of(orbiter.pillar(), orbiter.orbiter()), orbiter.mice().stream(),
                    orbiter.walls().stream()).<Resource>flatMap(entities -> entities).toList();
            resourceStore.applyChildren(areaId, children, List.of(), null);
            resourceStore.create(orbiter.pebbles(), orbiter.orbiter().id());
            levelLog.start(areaId, Map.of("profile", OrbiterGame.PROFILE));
            areaAdvance.refreshQueue(areaId);
            areaAdvance.announce(areaId);
        });
        return new Made(gameId, areaId, orbiter.orbiter().id());
    }
}
