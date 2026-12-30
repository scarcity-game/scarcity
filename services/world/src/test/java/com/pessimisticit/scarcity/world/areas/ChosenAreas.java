package com.pessimisticit.scarcity.world.areas;

import com.pessimisticit.scarcity.world.model.Draws;
import com.pessimisticit.scarcity.world.model.GameSeed;
import com.pessimisticit.scarcity.world.model.rules.Dungeon;
import com.pessimisticit.scarcity.world.model.rules.SpawnTable;
import com.pessimisticit.scarcity.world.seed.AreaShape;
import com.pessimisticit.scarcity.world.seed.GeneratedAreas;
import com.pessimisticit.scarcity.world.seed.GeneratedAreas.GeneratedArea;
import java.util.SplittableRandom;
import java.util.concurrent.atomic.AtomicReference;
import java.util.random.RandomGenerator;
import org.springframework.context.annotation.Primary;

/**
 * The service's area maker, which a test can hand the next area it makes: one of a chosen strategy, the same every
 * run. Otherwise areas come from the service's unseeded source, of whatever strategy it draws.
 */
@Primary
public class ChosenAreas extends AreaMaker {

    /** Small, quick areas. */
    private static final AreaShape.Ranges SMALL = new AreaShape.Ranges(20.0, 30.0, 15.0, 22.0, 1.0, 1.3);

    private final SpawnTable spawnTable;
    private final AtomicReference<GeneratedArea> next;

    ChosenAreas(RandomGenerator rng, GenerationLog generationLog, Dungeon dungeon) {
        super(rng, generationLog, dungeon);
        this.spawnTable = dungeon.main();
        this.next = new AtomicReference<>();
    }

    /**
     * Makes an area of {@code strategy}, one of {@link GeneratedAreas#STRATEGIES}, at {@code depth}: the next one the
     * service makes.
     */
    public GeneratedArea choose(String strategy, int depth) {
        // The strategy is an area's first draw.
        long seed = 0;
        while (!strategy.equals(GeneratedAreas.STRATEGIES.get(
                new Draws(new SplittableRandom(seed)).categorical(GeneratedAreas.STRATEGY_WEIGHTS).value()))) {
            seed++;
        }
        GeneratedArea generated = new GeneratedAreas(SMALL, spawnTable).make(depth, new SplittableRandom(seed));
        next.set(generated);
        return generated;
    }

    @Override
    public GeneratedArea make(Place place, int ups, GameSeed seed) {
        GeneratedArea chosen = next.getAndSet(null);
        return chosen == null ? super.make(place, ups, seed) : chosen;
    }
}
