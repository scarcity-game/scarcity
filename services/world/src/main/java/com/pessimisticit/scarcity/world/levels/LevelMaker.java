package com.pessimisticit.scarcity.world.levels;

import com.pessimisticit.scarcity.world.model.rules.SpawnTable;
import com.pessimisticit.scarcity.world.seed.Levels;
import java.util.random.RandomGenerator;
import org.springframework.stereotype.Component;

/** Makes the levels below the first (#395) from the service's random source, their size from {@code world.levels} and their mobs and finds from the spawn table, and begins their logs. */
@Component
public class LevelMaker {

    private final RandomGenerator rng;
    private final LevelProperties levelProperties;
    private final LevelLog levelLog;
    private final SpawnTable spawnTable;

    LevelMaker(RandomGenerator rng, LevelProperties levelProperties, LevelLog levelLog,
            SpawnTable spawnTable) {
        this.spawnTable = spawnTable;
        this.rng = rng;
        this.levelProperties = levelProperties;
        this.levelLog = levelLog;
    }

    /** The level at {@code depth}. */
    public Levels.Level make(int depth) {
        return Levels.make(depth, rng, levelProperties.ranges(), spawnTable);
    }

    /** Begins the log of {@code areaId}, a made {@code level}, with how it was made. */
    public void begin(String areaId, Levels.Level level) {
        levelLog.start(areaId, level);
    }
}
