package com.pessimisticit.scarcity.world.levels;

import com.pessimisticit.scarcity.world.model.Draws;
import com.pessimisticit.scarcity.world.model.GameSeed;
import com.pessimisticit.scarcity.world.model.rules.Dungeon;
import com.pessimisticit.scarcity.world.model.rules.SpawnTable;
import com.pessimisticit.scarcity.world.seed.LevelShape;
import com.pessimisticit.scarcity.world.seed.Levels;
import java.util.SplittableRandom;
import java.util.concurrent.atomic.AtomicReference;
import java.util.random.RandomGenerator;
import org.springframework.context.annotation.Primary;

/**
 * The service's level maker, which a test can hand the next level it makes: one of a chosen strategy, the same every
 * run. Otherwise levels come from the service's unseeded source, of whatever strategy it draws.
 */
@Primary
public class ChosenLevels extends LevelMaker {

    /** Small, quick levels. */
    private static final LevelShape.Ranges SMALL = new LevelShape.Ranges(20.0, 30.0, 15.0, 22.0, 1.0, 1.3);

    private final SpawnTable spawnTable;
    private final AtomicReference<Levels.Level> next;

    ChosenLevels(RandomGenerator rng, LevelProperties levelProperties, LevelLog levelLog, Dungeon dungeon) {
        super(rng, levelProperties, levelLog, dungeon);
        this.spawnTable = dungeon.main();
        this.next = new AtomicReference<>();
    }

    /**
     * Makes a level of {@code strategy}, one of {@link Levels#STRATEGIES}, at {@code depth}: the next one the service
     * makes.
     */
    public Levels.Level choose(String strategy, int depth) {
        // The strategy is a level's first draw.
        long seed = 0;
        while (!strategy.equals(Levels.STRATEGIES.get(
                new Draws(new SplittableRandom(seed)).categorical(Levels.STRATEGY_WEIGHTS).value()))) {
            seed++;
        }
        Levels.Level level = new Levels(SMALL, spawnTable).make(depth, new SplittableRandom(seed));
        next.set(level);
        return level;
    }

    @Override
    public Levels.Level make(Place place, int ups, GameSeed seed) {
        Levels.Level chosen = next.getAndSet(null);
        return chosen == null ? super.make(place, ups, seed) : chosen;
    }
}
