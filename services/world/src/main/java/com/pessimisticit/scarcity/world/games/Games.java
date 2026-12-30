package com.pessimisticit.scarcity.world.games;

import com.pessimisticit.scarcity.world.WorldBuildProperties;
import com.pessimisticit.scarcity.world.levels.LevelMaker;
import com.pessimisticit.scarcity.world.model.Owner;
import com.pessimisticit.scarcity.world.model.character.Characters;
import com.pessimisticit.scarcity.world.seed.DescentGame;
import com.pessimisticit.scarcity.world.seed.DiveGame;
import com.pessimisticit.scarcity.world.seed.DungeonStart;
import java.util.random.RandomGenerator;
import org.springframework.stereotype.Component;

/**
 * Makes new games from a profile (#455, docs/games.md, "New games") and has each stored as it
 * starts ({@link GameStore}), as at a seed.
 */
@Component
public class Games {

    /** A made game: its id, its one area's, and the caller's entity in it. */
    record Made(String game, String area, String entity) {
    }

    private final GameStore gameStore;
    private final RandomGenerator rng;
    private final WorldBuildProperties worldBuildProperties;
    private final LevelMaker levelMaker;
    private final Characters characters;

    Games(GameStore gameStore, RandomGenerator rng, WorldBuildProperties worldBuildProperties, LevelMaker levelMaker,
            Characters characters) {
        this.gameStore = gameStore;
        this.rng = rng;
        this.worldBuildProperties = worldBuildProperties;
        this.levelMaker = levelMaker;
        this.characters = characters;
    }

    /**
     * A dive game owned by {@code owner} (#504): depth 0 made as a crossing makes a level, the diver up for the
     * {@code diver} service, and a reload published for the area so the turn feed hands the diver its first turn.
     * {@code entity} is the diver: the owner plays nothing in it.
     */
    Made dive(Owner owner) {
        return begin(new DiveGame(worldBuildProperties.sha()).make(owner, levelMaker.first(), rng));
    }

    /**
     * A descent made by {@code owner} (#1508), who plays a character of their choice in it: depth 0 made as a crossing
     * makes a level, the character up on its stairs up with its starting gear.
     *
     * @throws IllegalArgumentException if the options' character names a race, class or background there isn't
     */
    Made descent(DescentGame.Options options, Owner owner) {
        return begin(new DescentGame(characters)
                .make(options, owner, levelMaker.first(), rng, worldBuildProperties.sha()));
    }

    /** Stores a dive or a descent as it starts. */
    private Made begin(DungeonStart dungeonStart) {
        gameStore.dungeon(dungeonStart);
        return new Made(dungeonStart.game().id(), dungeonStart.area().id(), dungeonStart.traveller().creature().id());
    }
}
