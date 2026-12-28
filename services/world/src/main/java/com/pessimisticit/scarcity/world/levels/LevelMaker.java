package com.pessimisticit.scarcity.world.levels;

import com.pessimisticit.scarcity.world.model.rules.SpawnTable;
import com.pessimisticit.scarcity.world.seed.Levels;
import java.util.random.RandomGenerator;
import org.springframework.stereotype.Component;

/**
 * Makes the levels below the first (#395) from the service's random source, their size from {@code world.levels} and
 * their mobs and finds from the spawn table, and begins their logs.
 */
@Component
public class LevelMaker {

    private final RandomGenerator rng;
    private final Levels levels;
    private final LevelLog levelLog;

    LevelMaker(RandomGenerator rng, LevelProperties levelProperties, LevelLog levelLog,
            SpawnTable spawnTable) {
        this.rng = rng;
        this.levels = new Levels(levelProperties.ranges(), spawnTable);
        this.levelLog = levelLog;
    }

    /** A game's first level. */
    public Levels.Level first() {
        return make(0, 1);
    }

    /** The level at {@code depth}, with {@code ups} stairs up. */
    public Levels.Level make(int depth, int ups) {
        return levels.make(depth, ups, rng);
    }

    /** Begins the log of {@code areaId}, a made {@code level}, with how it was made. */
    public void begin(String areaId, Levels.Level level) {
        levelLog.start(areaId, level);
    }
}
