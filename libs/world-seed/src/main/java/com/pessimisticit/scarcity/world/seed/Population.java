package com.pessimisticit.scarcity.world.seed;

import com.pessimisticit.scarcity.world.gen.Chance;
import com.pessimisticit.scarcity.world.gen.Layout;
import com.pessimisticit.scarcity.world.gen.WorldGen;
import com.pessimisticit.scarcity.world.model.Cell;
import com.pessimisticit.scarcity.world.model.Creature;
import com.pessimisticit.scarcity.world.model.Draws;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Equipment;
import com.pessimisticit.scarcity.world.model.Item;
import com.pessimisticit.scarcity.world.model.Position;
import com.pessimisticit.scarcity.world.model.ResourceKind;
import com.pessimisticit.scarcity.world.model.mob.Variant;
import com.pessimisticit.scarcity.world.model.rules.Kit;
import com.pessimisticit.scarcity.world.model.rules.SpawnTable;
import com.pessimisticit.scarcity.world.model.rules.Spawned;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.random.RandomGenerator;
import java.util.stream.Stream;

/**
 * The mobs an area is made with (#1507): the {@code variants}, drawn from {@code spawnTable} before the area is laid
 * out, so its cells are sized for the biggest of them (#1519), then each made and put on one of
 * the layout's spawns ({@link #settle}). The {@code guards} of an altar are some of them, put round it instead
 * ({@link AltarSite#post}). Every draw is unlogged.
 */
record Population(SpawnTable spawnTable, int depth, List<Variant> variants, List<Variant> guards) {

    /** The fewest cells an area sized for a mob bigger than a person is across, so there is room to lay it out. */
    static final double CELLS_ACROSS = 16.0;

    /** What the biggest species' least cell side is taken times, so the drawn side has room to vary above it. */
    private static final double ROOM = 1.05;

    /**
     * The factor on a species' radius an area allows for: a creature's radius is varied about it ({@link Draws#vary},
     * sd {@link Draws#VARIATION}), and one more than three sd above it has probability 0.13%.
     */
    private static final double RADIUS_BOUND = 1.0 + 3.0 * Draws.VARIATION;

    /** The sd of how many mobs, or finds, an area has, as a share of the mean. */
    static final double COUNT_SD = 0.2;

    /** How far from every stairs a traveller may arrive by a mob starts, in metres, in an area with room for it. */
    static final double ARRIVAL_CLEAR = 5.0;

    Population {
        variants = List.copyOf(variants);
        guards = List.copyOf(guards);
    }

    /** Mobs with no altar to guard. */
    Population(SpawnTable spawnTable, int depth, List<Variant> variants) {
        this(spawnTable, depth, variants, List.of());
    }

    /**
     * The mobs of an area at {@code depth}: as many as an area in the box {@code counted} has ({@link #count}), each
     * by the table's weights, among those of radius {@code maxRadius} or less.
     */
    static Population draw(SpawnTable spawnTable, int depth, AreaShape.Box counted, double maxRadius,
            RandomGenerator rng) {
        int count = count(counted, spawnTable.dungeonBranch().squareMetresPerMob(), rng);
        List<Variant> variants = new ArrayList<>();
        for (int each = 0; each < count; each++) {
            variants.add(spawnTable.draw(rng, depth, maxRadius));
        }
        return new Population(spawnTable, depth, variants);
    }

    /**
     * As many mobs, {@code size} of them replaced by guards of one faction ({@link SpawnTable#band}); empty when it has
     * fewer than that.
     */
    Optional<Population> guarded(int size, double maxRadius, RandomGenerator rng) {
        if (variants.size() < size) {
            return Optional.empty();
        }
        return Optional.of(new Population(spawnTable, depth, variants.subList(size, variants.size()),
                spawnTable.band(rng, size, depth, maxRadius)));
    }

    /** The widest species {@code box} has room for: a box of cells it passes through is {@link #CELLS_ACROSS} wide. */
    static double maxRadius(AreaShape.Box box, AreaShape.Ranges ranges) {
        double widestCell = Math.min(box.width(), box.height()) / CELLS_ACROSS / (ROOM * ranges.sideMin());
        return widestCell * WorldGen.FILL / 2 / RADIUS_BOUND;
    }

    /**
     * How many of a thing an area in {@code box} has, one to so many {@code squareMetres}: a gaussian about the box's
     * area over them, rounded, at least one.
     */
    static int count(AreaShape.Box box, double squareMetres, RandomGenerator rng) {
        double mean = box.width() * box.height() / squareMetres;
        return (int) Math.max(1, Math.round(new Draws(rng).truncatedGaussian(mean, COUNT_SD * mean, 0.0, 2 * mean)
                .value()));
    }

    /** The radius the area's passages must let through: its biggest mob's, varied, and at least {@code least}. */
    double passerRadius(double least) {
        return Math.max(least, RADIUS_BOUND * Stream.concat(variants.stream(), guards.stream())
                .mapToDouble(Variant::radius).max().orElseThrow());
    }

    /**
     * Each of the variants but the guards made and placed, in order. For a mob its radius is varied; its spot
     * drawn from the spawns it is clear of the walls and of everyone on, {@link #ARRIVAL_CLEAR} from every stairs up if
     * any such is; the rest of it varied ({@link Spawned#varied}); then its kit, of the floor's qualities
     * ({@link SpawnTable#kit}), and for each item its enchantment if it is jewellery
     * ({@link SpawnTable#jewelled}) and its id. One with no spot left is not made.
     */
    List<Inhabitant> settle(Layout layout, double travellerRadius, RandomGenerator rng) {
        Spots spots = new Spots(layout, travellerRadius);
        Chance chance = new Chance(rng);
        List<Inhabitant> settled = new ArrayList<>();
        for (Variant variant : variants) {
            Entity base = variant.entity();
            double radius = new Draws(rng).vary(base.radius(), Draws.VARIATION).value();
            List<Position> free = spots.free(radius);
            if (!free.isEmpty()) {
                Position spot = free.get(chance.index(free.size()));
                spots.take(spot, radius);
                settled.add(made(base.withRadius(radius).withPosition(spot), rng));
            }
        }
        return settled;
    }

    /** One of {@code variant}, made at {@code spot}. */
    Inhabitant at(Variant variant, Position spot, RandomGenerator rng) {
        Entity base = variant.entity();
        double radius = new Draws(rng).vary(base.radius(), Draws.VARIATION).value();
        return made(base.withRadius(radius).withPosition(spot), rng);
    }

    private Inhabitant made(Entity placed, RandomGenerator rng) {
        Creature creature = (Creature) new Spawned(rng).varied(placed);
        List<Item> items = Kit.draw(rng, creature, spawnTable.kit(rng, creature.prototype(), depth)).stream()
                .map(item -> spawnTable.jewelled(rng, item, depth))
                .map(item -> item.<Item>withId(ResourceKind.ITEM.newId(rng))).toList();
        return new Inhabitant(new Equipment(creature, items).refreshed(0.0), items);
    }

    /** A spawn of a layout, {@code clearance} metres from the nearest wall. */
    private record Spot(Position position, double clearance) {
    }

    /** A layout's spawns, and who stands on them already: to begin with a traveller, on every stairs up. */
    private static final class Spots {

        /** The least gap between two bodies, or a body and a wall, in metres. */
        private static final double GAP = 0.05;

        /** How far apart, in metres, the two ways of computing one cell's centroid may put it. */
        private static final double SAME = 1e-6;

        private final List<Spot> spots;
        private final List<Position> arrivals;
        private final Map<Position, Double> taken;

        Spots(Layout layout, double travellerRadius) {
            arrivals = layout.ups();
            taken = new HashMap<>();
            arrivals.forEach(arrival -> take(arrival, travellerRadius));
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
            List<Position> far = free.stream()
                    .filter(spot -> arrivals.stream().allMatch(up -> spot.distanceTo(up) >= ARRIVAL_CLEAR))
                    .toList();
            return far.isEmpty() ? free : far;
        }
    }
}
