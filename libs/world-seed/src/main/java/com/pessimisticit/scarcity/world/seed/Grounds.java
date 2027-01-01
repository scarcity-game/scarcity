package com.pessimisticit.scarcity.world.seed;

import com.pessimisticit.scarcity.world.gen.Chance;
import com.pessimisticit.scarcity.world.gen.Generator;
import com.pessimisticit.scarcity.world.gen.Layout;
import com.pessimisticit.scarcity.world.gen.NoCave;
import com.pessimisticit.scarcity.world.gen.Outline;
import com.pessimisticit.scarcity.world.gen.WorldGen;
import com.pessimisticit.scarcity.world.model.Materials;
import com.pessimisticit.scarcity.world.model.rules.DungeonBranch;
import com.pessimisticit.scarcity.world.model.rules.SpawnTable;
import java.util.List;
import java.util.Optional;
import java.util.random.RandomGenerator;

/**
 * Lays out the {@link Ground} of an area: its size, who lives there, its shape and its layout, sized from {@code
 * ranges},
 * its mobs from {@code spawnTable}. Every draw is unlogged.
 */
record Grounds(AreaShape.Ranges ranges, SpawnTable spawnTable) {

    /**
     * How many grounds are drawn for an area before the roomiest of them is taken, short of the branch's least floor
     * or not: so small {@link AreaShape.Ranges}, which may hardly ever reach it, still make an area.
     */
    private static final int ATTEMPTS = 10;

    /**
     * The shapes an area may have (#387), in the order the outline draw indexes them:
     * a regular polygon of 3 to 8 sides stretched to its box (4 sides is the whole box), or a
     * star-shaped polygon in it, mostly not convex. The walls on its edge are
     * bedrock ({@link Materials#BEDROCK}).
     */
    private static final List<Outline> OUTLINES = List.of(Outline.Polygon.DEFAULT, Outline.Star.DEFAULT);

    /**
     * A ground of {@code way} with at least the branch's {@code minFloorArea} of floor and room for all of the
     * {@code stairs} up and at least {@code leastDowns} down. Another is drawn again whole, its size and openness too,
     * since either may be why it is small. A way with a part inlaid none of whose grounds had room for it is the plain
     * one of its cave's tiling.
     *
     * @throws IllegalStateException if none had room for the stairs: each of them leads up to one already there
     */
    Ground roomy(Strategy way, int depth, WorldGen.StairCount stairs, int leastDowns, RandomGenerator rng) {
        Optional<Ground> roomiest = roomiest(way, depth, stairs, leastDowns, rng);
        if (roomiest.isPresent()) {
            return roomiest.get();
        }
        if (way == Strategy.ALTAR) {
            return roomy(Strategy.VORONOI, depth, stairs, leastDowns, rng);
        }
        if (way == Strategy.FORTRESS) {
            return roomy(Strategy.PENROSE, depth, stairs, leastDowns, rng);
        }
        throw new IllegalStateException("area at depth " + depth + ": no room for " + stairs.ups()
                + " stairs up and " + leastDowns + " down in " + ATTEMPTS + " attempts");
    }

    /** The first of the grounds drawn with floor enough, else the roomiest; empty if none had room for the stairs. */
    private Optional<Ground> roomiest(Strategy way, int depth, WorldGen.StairCount stairs, int leastDowns,
            RandomGenerator rng) {
        double least = spawnTable.dungeonBranch().minFloorArea();
        Ground roomiest = null;
        for (int attempt = 0; attempt < ATTEMPTS && (roomiest == null || roomiest.floorArea() < least);
                attempt++) {
            Ground next = ground(way, depth, stairs, rng);
            if (next != null && next.holds(stairs.ups(), leastDowns)
                    && (roomiest == null || next.floorArea() > roomiest.floorArea())) {
                roomiest = next;
            }
        }
        return Optional.ofNullable(roomiest);
    }

    /**
     * A ground of {@code way}, drawn in this order: its width and height, the species of its mobs
     * ({@link Population#draw}), the guards of an altar or fortress among them, its cell side for the biggest of them
     * ({@link AreaShape}), its outline and openness, a Voronoi area's relaxation rounds, the altar's patch or the
     * fortress, then the layout. An extra large first floor has the mobs of an ordinary one, whose size is drawn after
     * its own: a new character is as weak in a bigger one. Null for a way with a part inlaid when there is no room for
     * it: too few mobs to guard it, none that fits, a stairs up within {@link Population#ARRIVAL_CLEAR} of its guards,
     * or an altar that would shut a way.
     */
    private Ground ground(Strategy way, int depth, WorldGen.StairCount stairs, RandomGenerator rng) {
        Chance chance = new Chance(rng);
        DungeonBranch branch = spawnTable.dungeonBranch();
        boolean large = branch.extraLargeDepths().contains(depth);
        AreaShape.Box box = (large ? ranges.extraLarge() : ranges).box(chance);
        Optional<Population> population = population(way, depth, box, rng);
        if (population.isEmpty()) {
            return null;
        }
        double passerRadius = population.get().passerRadius(GeneratedAreas.PASSER_RADIUS);
        AreaShape shape = box.shape(chance, passerRadius, ranges);
        Optional<Laying> laying = laying(way, shape, population.get(), passerRadius, chance);
        return laying.map(as -> {
            Optional<Layout> layout = laid(as, stairs, passerRadius, rng);
            AreaShape laid = new AreaShape(as.frame().width(), as.frame().height(), as.frame().side());
            return layout.map(made -> new Ground(box, population.get(), passerRadius, laid, as, made)).orElse(null);
        }).filter(Ground::clearOfGuards).filter(Ground::clearOfAltar).orElse(null);
    }

    /** The layout of {@code laying}; empty when what it has inlaid leaves no cave with room round it. */
    private static Optional<Layout> laid(Laying laying, WorldGen.StairCount stairs, double passerRadius,
            RandomGenerator rng) {
        try {
            return Optional.of(new WorldGen(laying.tessellation(), laying.generator())
                    .make(laying.frame(), stairs, passerRadius, rng));
        } catch (NoCave noCave) {
            if (laying.site() == null) {
                throw noCave;
            }
            return Optional.empty();
        }
    }

    /** How {@code way} lays out {@code shape}; empty when what it has inlaid doesn't fit. */
    private Optional<Laying> laying(Strategy way, AreaShape shape, Population population, double passerRadius,
            Chance chance) {
        Outline outline = OUTLINES.get(chance.index(OUTLINES.size()));
        double openness = way.openness().draw(chance);
        Generator generator = way.openness().generator().of(openness, shape, outline.leastShare());
        Laying plain = new Laying(new WorldGen.Frame(shape.width(), shape.height(), shape.cellSide(), outline),
                way.tessellation().of(chance), generator, null);
        if (way == Strategy.ALTAR) {
            return plain.withAltar(Openness.caveSettings(openness, shape, outline.leastShare()),
                    new AltarSite.Need(passerRadius, population.guards().size()), chance);
        }
        if (way == Strategy.FORTRESS) {
            return plain.withFortress(Openness.caveSettings(openness, shape, outline.leastShare()), passerRadius,
                    chance);
        }
        return Optional.of(plain);
    }

    /** Who lives in an area of {@code way}, its guards among them; empty if too few to guard what it has inlaid. */
    private Optional<Population> population(Strategy way, int depth, AreaShape.Box box, RandomGenerator rng) {
        boolean sizedUp = depth == 0 && spawnTable.dungeonBranch().extraLargeDepths().contains(depth);
        AreaShape.Box counted = sizedUp ? ranges.box(new Chance(rng)) : box;
        double maxRadius = Population.maxRadius(box, ranges);
        Population drawn = Population.draw(spawnTable, depth, counted, maxRadius, rng);
        if (way == Strategy.ALTAR) {
            return drawn.guarded(AltarSite.LEAST_GUARDS + new Chance(rng).index(AltarSite.GUARD_COUNTS), maxRadius,
                    rng);
        }
        if (way == Strategy.FORTRESS) {
            return drawn.guarded(FortressSite.LEAST_GUARDS + new Chance(rng).index(FortressSite.GUARD_COUNTS),
                    maxRadius, rng);
        }
        return Optional.of(drawn);
    }
}
