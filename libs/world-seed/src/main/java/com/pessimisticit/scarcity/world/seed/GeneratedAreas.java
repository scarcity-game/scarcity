package com.pessimisticit.scarcity.world.seed;

import com.pessimisticit.scarcity.world.gen.CaveGenerator;
import com.pessimisticit.scarcity.world.gen.Chance;
import com.pessimisticit.scarcity.world.gen.DrunkardsWalkGenerator;
import com.pessimisticit.scarcity.world.gen.Generator;
import com.pessimisticit.scarcity.world.gen.Layout;
import com.pessimisticit.scarcity.world.gen.MazeGenerator;
import com.pessimisticit.scarcity.world.gen.Outline;
import com.pessimisticit.scarcity.world.gen.RoomsAndCorridors;
import com.pessimisticit.scarcity.world.gen.Tessellation;
import com.pessimisticit.scarcity.world.gen.WorldGen;
import com.pessimisticit.scarcity.world.model.Area;
import com.pessimisticit.scarcity.world.model.Cell;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Floor;
import com.pessimisticit.scarcity.world.model.Material;
import com.pessimisticit.scarcity.world.model.Materials;
import com.pessimisticit.scarcity.world.model.Position;
import com.pessimisticit.scarcity.world.model.Stairs;
import com.pessimisticit.scarcity.world.model.rules.DungeonBranch;
import com.pessimisticit.scarcity.world.model.rules.Promise;
import com.pessimisticit.scarcity.world.model.rules.SpawnTable;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.random.RandomGenerator;
import java.util.stream.Stream;

/**
 * Makes an area (#172, #311, #312) with {@code libs/world-gen}, sized for
 * a person and the biggest of its mobs: squares with rooms and corridors, or a Voronoi tessellation or an
 * aperiodic Penrose rhomb tiling, hexagons, the rhombille or the rhombitrihexagonal tiling with caves, or
 * squares or the rhombille tiling with a maze (#422), or a Voronoi tessellation with a drunkard's walk (#423),
 * drawn per area (a categorical over {@link #STRATEGIES} by {@link #STRATEGY_WEIGHTS}, about half of them Voronoi;
 * each is possible at every depth; choosing by depth is #418's; a Voronoi area
 * draws its relaxation rounds, #424). The stairs back up are at the layout's up point (where a
 * traveller arrives), the stairs down at its down point and its mobs ({@link Population}, #1507) at drawn
 * spawn points. Every area, depth 0 included, is made this
 * way; an area is a function of its depth and the draws from the random source
 * it is given.
 */
public final class GeneratedAreas {

    /**
     * The least radius that must pass every corridor: about a person's. An area with bigger mobs is made for them.
     */
    public static final double PASSER_RADIUS = 0.3;

    /**
     * How open an area is, drawn per area (#395) as a truncated gaussian centred on the old fixed value
     * (the constants are {@link AreaShape}'s), and what it makes of the generator.
     */
    private record Openness(double mean, double min, double max, GeneratorOf generator) {

        double draw(Chance chance) {
            return chance.truncatedGaussian(mean, AreaShape.OPENNESS_SD * mean, min, max);
        }
    }

    /** The generator for a drawn openness value, an area's shape and the least share of its box the outline covers. */
    @FunctionalInterface
    private interface GeneratorOf {
        Generator of(double openness, AreaShape shape, double share);
    }

    /**
     * Rooms and corridors: the room sides are today's times the drawn {@code factor}, but never under
     * {@link #ROOM_CELLS} cells across (a room a cell or two across cannot be made), the largest at least half as
     * big again as the smallest.
     */
    private static RoomsAndCorridors rooms(double factor, AreaShape shape) {
        RoomsAndCorridors.Settings base = RoomsAndCorridors.Settings.DEFAULT;
        double min = Math.max(base.minSide() * factor, ROOM_CELLS * shape.cellSide());
        double max = Math.max(base.maxSide() * factor, 1.5 * min);
        return new RoomsAndCorridors(new RoomsAndCorridors.Settings(base.minRooms(), base.maxRooms(), min, max,
                ROOM_ATTEMPTS));
    }

    /** The fewest cells across a room (today's smallest, 2.4 m of 0.8 m cells, is three). */
    private static final double ROOM_CELLS = 2.0;

    /** The caves an area of {@code shape} has, of the drawn {@code fill}. */
    private static CaveGenerator caves(double fill, AreaShape shape, double share) {
        return new CaveGenerator(caveSettings(fill, shape, share));
    }

    /**
     * Caves: the drawn {@code fill}, and {@code minRoomy}, the cells a disc must reach, kept to
     * {@link #ROOMY_SHARE} of the area's cells (at most today's 40), since a small area has few cells to ask for:
     * the cells of the least {@code share} of its box the outline may cover ({@link Outline#leastShare}).
     */
    private static CaveGenerator.Settings caveSettings(double fill, AreaShape shape, double share) {
        CaveGenerator.Settings base = CaveGenerator.Settings.DEFAULT;
        double cells = share * shape.width() * shape.height() / (shape.cellSide() * shape.cellSide());
        int roomy = (int) Math.max(1, Math.min(base.minRoomy(), Math.floor(ROOMY_SHARE * cells)));
        return new CaveGenerator.Settings(fill, base.smoothing(), base.minRegion(), roomy, CAVE_ATTEMPTS);
    }

    /**
     * How often a room that touches another is drawn again: today's 20 times five, as rooms are big for a small area.
     */
    private static final int ROOM_ATTEMPTS = 100;

    /**
     * How often a cave is drawn again before giving up: today's 10 times four, as an area with few cells fails a draw
     * more often.
     */
    private static final int CAVE_ATTEMPTS = 40;

    /** The share of an area's cells a cave must have a disc-sized way through; today's 40 of 675 is 6%. */
    private static final double ROOMY_SHARE = 0.06;

    private static final Openness ROOMS_OPENNESS = new Openness(AreaShape.ROOMS_MEAN, AreaShape.ROOMS_MIN,
            AreaShape.ROOMS_MAX, (factor, shape, _) -> rooms(factor, shape));
    private static final Openness CAVES_OPENNESS = new Openness(AreaShape.FILL_MEAN,
            AreaShape.FILL_MIN, AreaShape.FILL_MAX, GeneratedAreas::caves);
    private static final Openness MAZE_OPENNESS = new Openness(AreaShape.LOOPS_MEAN,
            AreaShape.LOOPS_MIN, AreaShape.LOOPS_MAX, (loops, _, _) -> maze(loops));

    private static final Openness WALK_OPENNESS = new Openness(AreaShape.WALK_MEAN,
            AreaShape.WALK_MIN, AreaShape.WALK_MAX, (open, _, _) -> walk(open));

    /** A drunkard's walk (#423) that opens {@code open} of the area it could. */
    private static DrunkardsWalkGenerator walk(double open) {
        DrunkardsWalkGenerator.Settings base = DrunkardsWalkGenerator.Settings.DEFAULT;
        return new DrunkardsWalkGenerator(
                new DrunkardsWalkGenerator.Settings(open, base.walkers(), base.straightness()));
    }

    /** A maze (#422) whose chambers the tree didn't join are joined with probability {@code loops}. */
    private static MazeGenerator maze(double loops) {
        return new MazeGenerator(new MazeGenerator.Settings(MazeGenerator.Settings.DEFAULT.chamber(), loops));
    }

    /** An area's tessellation, with any of its parameters that are drawn per area drawn from {@code chance}. */
    @FunctionalInterface
    private interface TessellationOf {
        Tessellation of(Chance chance);
    }

    /**
     * How likely each number of Lloyd relaxation rounds is for a Voronoi area (#424), indexed by the
     * rounds, 0 to 5: none leaves the raw Voronoi of uniform sites, chaotic, with many thin cells; more
     * rounds make the cells rounder and more even, near hexagonal. The most likely is 3, the rounds of
     * the areas that played well ({@link Tessellation.Voronoi#DEFAULT}).
     */
    public static final List<Double> RELAXATION_WEIGHTS = List.of(1.0, 1.0, 2.0, 3.0, 2.0, 1.0);

    /** A Voronoi tessellation of drawn rounds, a categorical by {@link #RELAXATION_WEIGHTS}. */
    private static Tessellation voronoi(Chance chance) {
        return new Tessellation.Voronoi(chance.categorical(RELAXATION_WEIGHTS));
    }

    /**
     * A way an area is made (#386): a tessellation, drawn after the openness ({@code tessellation}), and, from its
     * openness draw, a generator; named by the tessellation's type ({@code name}), or with the generator's after it
     * when the tessellation has another way ({@code squares-maze}, {@code voronoi-drunkards-walk}). The area's log
     * describes both as {@code {type, params}}, from them.
     */
    private record Strategy(String name, TessellationOf tessellation, Openness openness, double weight) {

        /** A way whose tessellation draws nothing. */
        static Strategy fixed(Tessellation tessellation, Openness openness, double weight) {
            return new Strategy(tessellation.type(), _ -> tessellation, openness, weight);
        }

        /** A maze on a tessellation that draws nothing (#422), named {@code <tessellation>-maze}. */
        static Strategy maze(Tessellation tessellation, double weight) {
            return new Strategy(tessellation.type() + "-maze", _ -> tessellation, MAZE_OPENNESS, weight);
        }
    }

    /** Caves on Voronoi, the way the most areas are made. */
    private static final Strategy VORONOI =
            new Strategy(Tessellation.Voronoi.DEFAULT.type(), GeneratedAreas::voronoi, CAVES_OPENNESS, 4.0);

    /**
     * Voronoi caves with an altar on an open patch of hexagons (docs/areas.md, "Altars"): 1 in 10 areas of a branch
     * that has altar fixtures. An area with no room for one is a {@link #VORONOI} one.
     */
    private static final Strategy ALTAR =
            new Strategy(VORONOI.name() + "-altar", GeneratedAreas::voronoi, CAVES_OPENNESS, 13.0 / 9);

    /** The ways an area is made, in the order the strategy draw indexes them. */
    private static final List<Strategy> WAYS = List.of(
            Strategy.fixed(new Tessellation.Squares(), ROOMS_OPENNESS, 1.0),
            VORONOI,
            Strategy.fixed(Tessellation.Penrose.DEFAULT, CAVES_OPENNESS, 1.0),
            Strategy.fixed(new Tessellation.Hexagons(), CAVES_OPENNESS, 1.0),
            Strategy.fixed(new Tessellation.Rhombille(), CAVES_OPENNESS, 1.0),
            Strategy.maze(new Tessellation.Squares(), 1.0),
            Strategy.maze(new Tessellation.Rhombille(), 1.0),
            new Strategy(Tessellation.Voronoi.DEFAULT.type() + "-drunkards-walk", GeneratedAreas::voronoi,
                    WALK_OPENNESS, 2.0),
            Strategy.fixed(new Tessellation.Rhombitrihexagonal(), CAVES_OPENNESS, 1.0),
            ALTAR);

    /** The ways' names, in the order the strategy draw indexes them. */
    public static final List<String> STRATEGIES = WAYS.stream().map(Strategy::name).toList();

    /** How likely each way is, in the order of {@link #STRATEGIES}: about half are Voronoi, the best liked. */
    public static final List<Double> STRATEGY_WEIGHTS = WAYS.stream().map(Strategy::weight).toList();

    /**
     * The shapes an area may have (#387), in the order the outline draw indexes them:
     * a regular polygon of 3 to 8 sides stretched to its box (4 sides is the whole box), or a
     * star-shaped polygon in it, mostly not convex. The walls on its edge are
     * bedrock ({@link Materials#BEDROCK}).
     */
    private static final List<Outline> OUTLINES = List.of(Outline.Polygon.DEFAULT, Outline.Star.DEFAULT);

    private final AreaShape.Ranges ranges;
    private final SpawnTable spawnTable;
    private final Map<Strategy, Double> ways;

    /** Areas sized from {@code ranges}, their mobs and finds from {@code spawnTable}. */
    public GeneratedAreas(AreaShape.Ranges ranges, SpawnTable spawnTable) {
        this.ranges = ranges;
        this.spawnTable = spawnTable;
        this.ways = waysOf(spawnTable.dungeonBranch());
    }

    /** The ways an area of {@code branch} may be made, by how likely, in the draw's order. */
    private static Map<Strategy, Double> waysOf(DungeonBranch branch) {
        if (!STRATEGIES.containsAll(branch.ways().keySet())) {
            throw new IllegalArgumentException("ways: " + branch.ways().keySet() + " are not all in " + STRATEGIES);
        }
        Map<Strategy, Double> ways = new LinkedHashMap<>();
        for (Strategy way : WAYS) {
            Double weight = branch.ways().isEmpty() ? Double.valueOf(way.weight()) : branch.ways().get(way.name());
            if (weight != null && (way != ALTAR || !branch.altarFixtures().isEmpty())) {
                ways.put(way, weight);
            }
        }
        return ways;
    }

    /** The main dungeon's areas, its mobs and items, at full size. */
    public static GeneratedAreas mainDungeon() {
        return new GeneratedAreas(AreaShape.Ranges.FULL, SpawnTable.of(SpawnTable.DUNGEON));
    }

    /**
     * A generated area: its {@code width} and {@code height} (the box [0, width) x [0, height), in metres) and
     * {@code cellSide} (#395), the {@code passage} its ways were made for ({@link Area#passage}), the
     * {@code material} its walls are made of, its walls (without ids), its
     * {@code cells} (with their ids; the walls keep their own polygons until the client draws cells, #354), the
     * stairs up (where a traveller arrives), leading nowhere yet, and down, which say where they lead but have no area
     * there until someone takes them (all without ids), its mobs (without ids),
     * the {@code finds} on its floor (their stashes without ids), its {@code scenery} (without ids), and how it was
     * made: the {@code tessellation} and
     * {@code generator}, each {@code {type, params}} (docs/log.md, {@code snapshot}), the {@code floor}, and the area's
     * {@code name} and {@code branch}.
     */
    public record GeneratedArea(int depth, double width, double height, double cellSide, double passage,
            Material material, List<Entity> walls, List<Cell> cells, List<Stairs> stairsUp,
            List<Stairs> stairsDown, List<Inhabitant> mobs, List<FilledStash> finds, List<Entity> scenery,
            Map<String, Object> tessellation, Map<String, Object> generator, Map<String, Object> outline,
            Floor floor, String name, String branch) {

        public GeneratedArea {
            walls = List.copyOf(walls);
            cells = List.copyOf(cells);
            stairsUp = List.copyOf(stairsUp);
            stairsDown = List.copyOf(stairsDown);
            mobs = List.copyOf(mobs);
            finds = List.copyOf(finds);
            scenery = List.copyOf(scenery);
        }

        /** The {@code area} resource, at area time 0, with no one to act. */
        public Area area() {
            return new Area(name, 0.0, depth, null, List.of()).withPassage(passage)
                    .withFloor(floor).withBranch(branch);
        }

        /** Where a game's first traveller starts: on the first stairs up. */
        public Position up() {
            return stairsUp.getFirst().position();
        }

        /** How it was made, as the first snapshot of its log says it (docs/log.md, {@code snapshot}). */
        public Map<String, Object> generation() {
            Map<String, Object> generation = new LinkedHashMap<>();
            generation.put("tessellation", tessellation);
            generation.put("generator", generator);
            generation.put("outline", outline);
            return generation;
        }
    }

    /** The area at {@code depth} with one stairs up, as a game's first has. */
    public GeneratedArea make(int depth, RandomGenerator rng) {
        return make(depth, 1, List.of(), List.of(), rng);
    }

    /**
     * The area at {@code depth}, every choice drawn from {@code rng}, none logged: the way it is
     * made and its wall material ({@link Chance#wallMaterial}), its {@link Ground}, where in their cells its stairs are
     * ({@link OpenFloor}), their masses, and each mob
     * made and placed ({@link Population#settle}), its floor, the finds that
     * lie on it ({@link Finds#lie}), and last its scenery ({@link Furnishing}). A crafted floor is made from its plan
     * instead ({@link PlannedArea}), with one stairs up.
     *
     * @param ups   how many stairs up it has: as many as lead down to it
     * @param wings the wings it has an entrance to, a stairs down each
     * @param promises the enchanted items it has whatever else lies there
     */
    public GeneratedArea make(int depth, int ups, List<DungeonBranch> wings, List<Promise> promises,
            RandomGenerator rng) {
        DungeonBranch branch = spawnTable.dungeonBranch();
        if (branch.plan() != null) {
            return new PlannedArea(spawnTable, depth).make(rng);
        }
        Chance chance = new Chance(rng);
        Strategy way = List.copyOf(ways.keySet()).get(chance.categorical(List.copyOf(ways.values())));
        Material material = chance.wallMaterial(branch.walls());
        Ground ground = roomyGround(way, depth, branch.isBottom(depth) ? new WorldGen.StairCount(ups, 1, 1)
                : new WorldGen.StairCount(ups, branch.minStairsDown() + wings.size(),
                        branch.maxStairsDown() + wings.size()), 1 + wings.size(), rng);
        AreaShape shape = ground.shape();
        AltarSite.Laying made = ground.laying();
        Layout layout = new OpenFloor(ground.paved()).withStairsAnywhere(
                new OpenFloor.Need(Math.max(STAIRS_CLEAR, ground.passerRadius() + WorldGen.MARGIN), Finds.APART), rng);
        List<Stairs> up = layout.ups().stream().map(at -> PlannedArea.varied(rng, Stairs.up("stairs up"), at)).toList();
        List<Stairs> down = branch.isBottom(depth) ? List.of() : down(depth, wings, layout.downs(), rng);
        List<Inhabitant> mobs = ground.population().settle(layout, PASSER_RADIUS, rng);
        AltarSite altarSite = ground.altarSite();
        List<Floor> floors = altarSite == null ? branch.floors()
                : branch.floors().stream().filter(each -> each != AltarSite.FLOOR).toList();
        Floor floor = floors.get(chance.index(floors.size()));
        List<FilledStash> finds = new Finds(spawnTable, depth, promises).lie(ground.box(), layout, altarSite, rng);
        List<Entity> there = Stream.<Entity>concat(mobs.stream().map(Inhabitant::creature),
                finds.stream().map(FilledStash::stash)).toList();
        List<Entity> scenery = new Furnishing(spawnTable, ground.passerRadius())
                .furnish(ground.box(), layout, there, altarSite, rng);
        return new GeneratedArea(depth, shape.width(), shape.height(), shape.cellSide(), ground.passerRadius(),
                material, layout.cellWalls(material, Materials.standard().get(Materials.BEDROCK)),
                layout.cells(), up, down, guarded(ground, mobs, rng), finds, scenery,
                typed(made.tessellation().type(),
                        made.tessellation().params(shape.width(), shape.height(), shape.cellSide())),
                typed(made.generator().type(), made.generator().params(ground.passerRadius() + WorldGen.MARGIN)),
                typed(made.frame().outline().type(), made.frame().outline().params()),
                floor, branch.areaName(depth), branch.name());
    }

    /** {@code mobs}, and the guards of the ground's altar if it has one, put round it. */
    private static List<Inhabitant> guarded(Ground ground, List<Inhabitant> mobs, RandomGenerator rng) {
        if (ground.altarSite() == null) {
            return mobs;
        }
        return Stream.concat(mobs.stream(), ground.altarSite().post(ground.population(), rng).stream()).toList();
    }

    /**
     * A stairs down {@code at} each place: the first and those after the wings' to the next area of the branch, the
     * second and on to {@code wings}, each in its turn.
     */
    private List<Stairs> down(int depth, List<DungeonBranch> wings, List<Position> at, RandomGenerator rng) {
        Stairs further = Stairs.down("stairs down").withLeadsTo(spawnTable.dungeonBranch().areaName(depth + 1));
        List<Stairs> down = new ArrayList<>();
        for (Position position : at) {
            int wing = down.size() - 1;
            down.add(PlannedArea.varied(rng, wing < 0 || wing >= wings.size() ? further
                    : further.into(wings.get(wing).name(), wings.get(wing).areaName(depth + 1)), position));
        }
        return down;
    }

    /** How far the middle of a stairs is from the walls where there is room, in metres: its radius. */
    private static final double STAIRS_CLEAR = 0.5;

    /**
     * How many grounds are drawn for an area before the roomiest of them is taken, short of the branch's least floor
     * or not: so small {@link AreaShape.Ranges}, which may hardly ever reach it, still make an area.
     */
    private static final int GROUND_ATTEMPTS = 10;

    /**
     * A ground of {@code way} with at least the branch's {@code minFloorArea} of floor and room for all of the
     * {@code stairs} up and at least {@code leastDowns} down. Another is drawn again whole, its size and openness too,
     * since either may be why it is small. An altar's way none of whose grounds had room for one is the plain
     * {@link #VORONOI} one.
     *
     * @throws IllegalStateException if none had room for the stairs: each of them leads up to one already there
     */
    private Ground roomyGround(Strategy way, int depth, WorldGen.StairCount stairs, int leastDowns,
            RandomGenerator rng) {
        Optional<Ground> roomiest = roomiest(way, depth, stairs, leastDowns, rng);
        if (roomiest.isPresent()) {
            return roomiest.get();
        }
        if (way == ALTAR) {
            return roomyGround(VORONOI, depth, stairs, leastDowns, rng);
        }
        throw new IllegalStateException("area at depth " + depth + ": no room for " + stairs.ups()
                + " stairs up and " + leastDowns + " down in " + GROUND_ATTEMPTS + " attempts");
    }

    /** The first of the grounds drawn with floor enough, else the roomiest; empty if none had room for the stairs. */
    private Optional<Ground> roomiest(Strategy way, int depth, WorldGen.StairCount stairs, int leastDowns,
            RandomGenerator rng) {
        double least = spawnTable.dungeonBranch().minFloorArea();
        Ground roomiest = null;
        for (int attempt = 0; attempt < GROUND_ATTEMPTS && (roomiest == null || roomiest.floorArea() < least);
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
     * ({@link Population#draw}), an altar's guards among them, its cell side for the biggest of them
     * ({@link AreaShape}), its outline and openness, a Voronoi area's relaxation rounds, an altar's patch, then the
     * layout. An extra large first floor has the mobs of an ordinary one, whose size is drawn after its own: a new
     * character is as weak in a bigger one. Null for a way with an altar when there is no room for it: too few mobs to
     * guard it, no patch that fits, a stairs up within {@link Population#ARRIVAL_CLEAR} of its guards, or an altar that
     * would shut a way.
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
        double passerRadius = population.get().passerRadius(PASSER_RADIUS);
        AreaShape shape = box.shape(chance, passerRadius, ranges);
        Outline outline = OUTLINES.get(chance.index(OUTLINES.size()));
        double openness = way.openness().draw(chance);
        Generator generator = way.openness().generator().of(openness, shape, outline.leastShare());
        AltarSite.Laying plain = new AltarSite.Laying(
                new WorldGen.Frame(shape.width(), shape.height(), shape.cellSide(), outline),
                way.tessellation().of(chance), generator, null);
        Optional<AltarSite.Laying> laying = way != ALTAR ? Optional.of(plain) : plain.withAltar(
                caveSettings(openness, shape, outline.leastShare()),
                new AltarSite.Need(passerRadius, population.get().guards().size()), chance);
        return laying.map(as -> {
            Layout layout = new WorldGen(as.tessellation(), as.generator())
                    .make(as.frame(), stairs, passerRadius, rng);
            return new Ground(box, population.get(), passerRadius, shape, as, layout);
        }).filter(Ground::clearOfGuards).filter(Ground::clearOfAltar).orElse(null);
    }

    /** Who lives in an area of {@code way}, an altar's guards among them; empty if too few to guard one. */
    private Optional<Population> population(Strategy way, int depth, AreaShape.Box box, RandomGenerator rng) {
        boolean sizedUp = depth == 0 && spawnTable.dungeonBranch().extraLargeDepths().contains(depth);
        AreaShape.Box counted = sizedUp ? ranges.box(new Chance(rng)) : box;
        double maxRadius = Population.maxRadius(box, ranges);
        Population drawn = Population.draw(spawnTable, depth, counted, maxRadius, rng);
        return way != ALTAR ? Optional.of(drawn)
                : drawn.guarded(AltarSite.LEAST_GUARDS + new Chance(rng).index(AltarSite.GUARD_COUNTS), maxRadius,
                        rng);
    }

    /** {@code {type, params}}, in that order. */
    static Map<String, Object> typed(String type, Map<String, Object> params) {
        Map<String, Object> typed = new LinkedHashMap<>();
        typed.put("type", type);
        typed.put("params", Collections.unmodifiableMap(params));
        return Collections.unmodifiableMap(typed);
    }
}
