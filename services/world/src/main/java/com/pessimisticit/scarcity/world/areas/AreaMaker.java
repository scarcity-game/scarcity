package com.pessimisticit.scarcity.world.areas;

import com.pessimisticit.scarcity.world.model.GameSeed;
import com.pessimisticit.scarcity.world.model.rules.Dungeon;
import com.pessimisticit.scarcity.world.model.rules.SpawnTable;
import com.pessimisticit.scarcity.world.seed.AreaShape;
import com.pessimisticit.scarcity.world.seed.GeneratedAreas;
import com.pessimisticit.scarcity.world.seed.GeneratedAreas.GeneratedArea;
import java.util.List;
import java.util.random.RandomGenerator;
import java.util.stream.Stream;
import org.springframework.stereotype.Component;

/**
 * Makes the areas (#395) from the service's random source, their
 * mobs and finds from the spawn table, and begins their logs.
 */
@Component
public class AreaMaker {

    private final RandomGenerator rng;
    private final Dungeon dungeon;
    private final GenerationLog generationLog;

    AreaMaker(RandomGenerator rng, GenerationLog generationLog, Dungeon dungeon) {
        this.rng = rng;
        this.dungeon = dungeon;
        this.generationLog = generationLog;
    }

    /** A game's first area. */
    public GeneratedArea first() {
        return make(new Place(null, 0), 1, null);
    }

    /** Where an area is: the name of its branch, null for the main dungeon, and its depth. */
    public record Place(String branch, int depth) {
    }

    /**
     * The area at {@code place}, with {@code ups} stairs up, in the game made from {@code seed} (null: it has none):
     * an area of the main dungeon has the entrances that game has there ({@link Dungeon#wingsFrom}, {@link
     * Dungeon#craftedFrom}), and what it was
     * promised ({@link Dungeon#promises}).
     */
    public GeneratedArea make(Place place, int ups, GameSeed seed) {
        SpawnTable table = dungeon.branch(place.branch());
        boolean main = table.equals(dungeon.main());
        return new GeneratedAreas(AreaShape.Ranges.FULL, table).make(place.depth(), ups,
                main ? Stream.concat(dungeon.wingsFrom(place.depth(), seed).stream(),
                        dungeon.craftedFrom(place.depth(), seed).stream()).toList() : List.of(),
                main ? dungeon.promises(place.depth(), seed) : List.of(), rng);
    }

    /** Begins the log of {@code areaId}, made as {@code generated}, with how it was made. */
    public void begin(String areaId, GeneratedArea generated) {
        generationLog.start(areaId, generated);
    }
}
