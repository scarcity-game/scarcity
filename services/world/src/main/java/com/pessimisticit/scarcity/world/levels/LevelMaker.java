package com.pessimisticit.scarcity.world.levels;

import com.pessimisticit.scarcity.world.model.GameSeed;
import com.pessimisticit.scarcity.world.model.rules.Dungeon;
import com.pessimisticit.scarcity.world.model.rules.SpawnTable;
import com.pessimisticit.scarcity.world.seed.Levels;
import java.util.List;
import java.util.random.RandomGenerator;
import java.util.stream.Stream;
import org.springframework.stereotype.Component;

/**
 * Makes the levels below the first (#395) from the service's random source, their size from {@code world.levels} and
 * their mobs and finds from the spawn table, and begins their logs.
 */
@Component
public class LevelMaker {

    private final RandomGenerator rng;
    private final LevelProperties levelProperties;
    private final Dungeon dungeon;
    private final LevelLog levelLog;

    LevelMaker(RandomGenerator rng, LevelProperties levelProperties, LevelLog levelLog,
            Dungeon dungeon) {
        this.rng = rng;
        this.levelProperties = levelProperties;
        this.dungeon = dungeon;
        this.levelLog = levelLog;
    }

    /** A game's first level. */
    public Levels.Level first() {
        return make(new Place(null, 0), 1, null);
    }

    /** Where a level is: the name of its branch, null for the main dungeon, and its depth. */
    public record Place(String branch, int depth) {
    }

    /**
     * The level at {@code place}, with {@code ups} stairs up, in the game made from {@code seed} (null: it has none):
     * a level of the main dungeon has the entrances that game has there ({@link Dungeon#wingsFrom}, {@link
     * Dungeon#craftedFrom}), and what it was
     * promised ({@link Dungeon#promises}).
     */
    public Levels.Level make(Place place, int ups, GameSeed seed) {
        SpawnTable table = dungeon.branch(place.branch());
        boolean main = table.equals(dungeon.main());
        return new Levels(levelProperties.ranges(), table).make(place.depth(), ups,
                main ? Stream.concat(dungeon.wingsFrom(place.depth(), seed).stream(),
                        dungeon.craftedFrom(place.depth(), seed).stream()).toList() : List.of(),
                main ? dungeon.promises(place.depth(), seed) : List.of(), rng);
    }

    /** Begins the log of {@code areaId}, a made {@code level}, with how it was made. */
    public void begin(String areaId, Levels.Level level) {
        levelLog.start(areaId, level);
    }
}
