package com.pessimisticit.scarcity.world.seed;

import com.pessimisticit.scarcity.world.gen.Chance;
import com.pessimisticit.scarcity.world.gen.Layout;
import com.pessimisticit.scarcity.world.gen.WorldGen;
import com.pessimisticit.scarcity.world.model.Cell;
import com.pessimisticit.scarcity.world.model.Creature;
import com.pessimisticit.scarcity.world.model.Draws;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Equipment;
import com.pessimisticit.scarcity.world.model.Ids;
import com.pessimisticit.scarcity.world.model.Item;
import com.pessimisticit.scarcity.world.model.Position;
import com.pessimisticit.scarcity.world.model.Prototypes;
import com.pessimisticit.scarcity.world.model.ResourceKind;
import com.pessimisticit.scarcity.world.model.rules.Kit;
import com.pessimisticit.scarcity.world.model.rules.SpawnTable;
import com.pessimisticit.scarcity.world.model.rules.Spawned;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.random.RandomGenerator;

/**
 * The mobs a level is made with (#1507): their {@code species}, drawn from {@code spawnTable} before the level is laid
 * out, so its cells are sized for the biggest of them ({@link CreatureSet}, #1519), then each made and put on one of the
 * layout's spawns ({@link #settle}). Every draw is unlogged.
 */
record Population(SpawnTable spawnTable, int depth, List<String> species) {

    /** The fewest cells a level sized for a mob bigger than the diver is across, so there is room to lay it out. */
    static final double CELLS_ACROSS = 16.0;

    /** What the biggest species' least cell side is taken times, so the drawn side has room to vary above it. */
    private static final double ROOM = 1.05;

    /** The sd of how many mobs, or finds, a level has, as a share of the mean. */
    static final double COUNT_SD = 0.2;

    /** How far from the stairs a traveller arrives by a mob starts, in metres, on a level with room for it. */
    static final double ARRIVAL_CLEAR = 5.0;

    Population {
        species = List.copyOf(species);
    }

    /**
     * The species of a level at {@code depth} in {@code box}: how many ({@link #count}), then each by the table's
     * weights, among the species small enough that a box of cells they pass through is still {@link #CELLS_ACROSS}
     * across.
     */
    static Population draw(SpawnTable spawnTable, int depth, LevelShape.Box box, LevelShape.Ranges ranges,
            RandomGenerator rng) {
        int count = count(box, spawnTable.dungeonBranch().squareMetresPerMob(), rng);
        double widestCell = Math.min(box.width(), box.height()) / CELLS_ACROSS / (ROOM * ranges.sideMin());
        double maxRadius = widestCell * WorldGen.FILL / 2 / CreatureSet.RADIUS_BOUND;
        List<String> species = new ArrayList<>();
        for (int each = 0; each < count; each++) {
            species.add(spawnTable.draw(rng, depth, maxRadius));
        }
        return new Population(spawnTable, depth, species);
    }

    /**
     * How many of a thing a level in {@code box} has, one to so many {@code squareMetres}: a gaussian about the box's area
     * over them, rounded, at least one.
     */
    static int count(LevelShape.Box box, double squareMetres, RandomGenerator rng) {
        double mean = box.width() * box.height() / squareMetres;
        return (int) Math.max(1, Math.round(Draws.truncatedGaussian(rng, mean, COUNT_SD * mean, 0.0, 2 * mean).value()));
    }

    /** The radius the level's passages must let through: its biggest creature's, and at least {@code least}. */
    double passerRadius(double least) {
        return Math.max(least, CreatureSet.of(species).radius());
    }

    /**
     * Each of the species made and placed, in order. A mob is made as a den makes one: its radius varied; its spot
     * drawn from the spawns it is clear of the walls and of everyone on, {@link #ARRIVAL_CLEAR} from the stairs up if
     * any such is; the rest of it varied ({@link Spawned#varied}); then its kit, of the floor's qualities
     * ({@link SpawnTable#kit}), and each item's id. One with no spot left is not made.
     */
    List<Inhabitant> settle(Layout layout, double travellerRadius, RandomGenerator rng) {
        Spots spots = new Spots(layout, travellerRadius);
        Chance chance = new Chance(rng);
        List<Inhabitant> settled = new ArrayList<>();
        for (String name : species) {
            Entity base = Prototypes.get(name);
            double radius = Draws.vary(rng, base.radius(), Draws.VARIATION).value();
            List<Position> free = spots.free(radius);
            if (!free.isEmpty()) {
                Position spot = free.get(chance.index(free.size()));
                spots.take(spot, radius);
                settled.add(made(base.withRadius(radius).withPosition(spot), rng));
            }
        }
        return settled;
    }

    private Inhabitant made(Entity placed, RandomGenerator rng) {
        Creature creature = (Creature) Spawned.varied(rng, placed);
        List<Item> items = Kit.draw(rng, creature, spawnTable.kit(rng, creature.prototype(), depth)).stream()
                .map(item -> item.<Item>withId(Ids.newId(ResourceKind.ITEM, rng))).toList();
        return new Inhabitant(new Equipment(creature, items).refreshed(), items);
    }

    /** A spawn of a layout, {@code clearance} metres from the nearest wall. */
    private record Spot(Position position, double clearance) {
    }

    /** A layout's spawns, and who stands on them already: the traveller on the stairs up, to begin with. */
    private static final class Spots {

        /** The least gap between two bodies, or a body and a wall, in metres. */
        private static final double GAP = 0.05;

        /** How far apart, in metres, the two ways of computing one cell's centroid may put it. */
        private static final double SAME = 1e-6;

        private final List<Spot> spots;
        private final Position arrival;
        private final Map<Position, Double> taken;

        Spots(Layout layout, double travellerRadius) {
            arrival = layout.up();
            taken = new HashMap<>();
            take(arrival, travellerRadius);
            List<Cell> floor = layout.cells().stream().filter(cell -> cell.clearance() != null).toList();
            spots = new ArrayList<>();
            for (Position spawn : layout.spawns()) {
                floor.stream().filter(cell -> cell.position().distanceTo(spawn) < SAME).findFirst()
                        .ifPresent(cell -> spots.add(new Spot(spawn, cell.clearance())));
            }
        }

        void take(Position spot, double radius) {
            taken.put(spot, radius);
        }

        /** The spawns a body of {@code radius} fits on, only those far from the arrival if there are any. */
        List<Position> free(double radius) {
            List<Position> free = spots.stream()
                    .filter(spot -> spot.clearance() > radius + GAP)
                    .map(Spot::position)
                    .filter(spot -> taken.entrySet().stream().allMatch(
                            other -> other.getKey().distanceTo(spot) > other.getValue() + radius + GAP))
                    .toList();
            List<Position> far = free.stream().filter(spot -> spot.distanceTo(arrival) >= ARRIVAL_CLEAR).toList();
            return far.isEmpty() ? free : far;
        }
    }
}
