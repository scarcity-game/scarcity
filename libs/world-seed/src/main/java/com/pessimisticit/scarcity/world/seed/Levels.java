package com.pessimisticit.scarcity.world.seed;

import com.pessimisticit.scarcity.world.gen.CaveGenerator;
import com.pessimisticit.scarcity.world.gen.Chance;
import com.pessimisticit.scarcity.world.gen.DrunkardsWalkGenerator;
import com.pessimisticit.scarcity.world.gen.Generator;
import com.pessimisticit.scarcity.world.gen.Layout;
import com.pessimisticit.scarcity.world.gen.MaterialDraws;
import com.pessimisticit.scarcity.world.gen.MazeGenerator;
import com.pessimisticit.scarcity.world.gen.Outline;
import com.pessimisticit.scarcity.world.gen.RoomsAndCorridors;
import com.pessimisticit.scarcity.world.gen.Tessellation;
import com.pessimisticit.scarcity.world.gen.WorldGen;
import com.pessimisticit.scarcity.world.model.Area;
import com.pessimisticit.scarcity.world.model.Cell;
import com.pessimisticit.scarcity.world.model.Controller;
import com.pessimisticit.scarcity.world.model.Draws;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Floor;
import com.pessimisticit.scarcity.world.model.Material;
import com.pessimisticit.scarcity.world.model.Materials;
import com.pessimisticit.scarcity.world.model.Position;
import com.pessimisticit.scarcity.world.model.Prototypes;
import com.pessimisticit.scarcity.world.model.Stairs;
import com.pessimisticit.scarcity.world.model.rules.SpawnTable;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.random.RandomGenerator;

/**
 * Makes a dive level (#172, #311, #312) with {@code libs/world-gen}, sized for
 * the diver and the biggest of its mobs: squares with rooms and corridors, or a Voronoi tessellation or an
 * aperiodic Penrose rhomb tiling, hexagons or the rhombille tiling with caves, or squares or the rhombille
 * tiling with a maze (#422), or a Voronoi tessellation with a drunkard's walk (#423), drawn per level
 * (a categorical over {@link #STRATEGIES} by {@link #STRATEGY_WEIGHTS}, Voronoi caves twice as likely as
 * each of the others, so each is possible at every depth; choosing by depth is #418's; a Voronoi level
 * draws its relaxation rounds, #424). The stairs back up are at the layout's up point (where a
 * traveller arrives), the stairs down at its down point and its mobs ({@link Population}, #1507) at drawn
 * spawn points. Every level, the dive game's depth 0 included, is made this
 * way; a level is a function of its depth and the draws from the random source
 * it is given.
 */
public final class Levels {

    /** The least radius that must pass every corridor: the diver's ({@code seed/diver.json}). A level with bigger mobs is made for them. */
    public static final double PASSER_RADIUS = 0.3;

    /**
     * How open a level is, drawn per level (#395) as a truncated gaussian centred on the old fixed value
     * (the constants are {@link LevelShape}'s), and what it makes of the generator.
     */
    private record Openness(double mean, double min, double max, GeneratorOf generator) {

        double draw(Chance chance) {
            return chance.truncatedGaussian(mean, LevelShape.OPENNESS_SD * mean, min, max);
        }
    }

    /**
     * Rooms and corridors: the room sides are today's times the drawn {@code factor}, but never under
     * {@link #ROOM_CELLS} cells across (a room a cell or two across cannot be made), the largest at least half as
     * big again as the smallest.
     */
    /** The generator for a drawn openness value, a level's shape and the least share of its box the outline covers. */
    @FunctionalInterface
    private interface GeneratorOf {
        Generator of(double openness, LevelShape shape, double share);
    }

    private static RoomsAndCorridors rooms(double factor, LevelShape shape, double share) {
        RoomsAndCorridors.Settings base = RoomsAndCorridors.Settings.DEFAULT;
        double min = Math.max(base.minSide() * factor, ROOM_CELLS * shape.cellSide());
        double max = Math.max(base.maxSide() * factor, 1.5 * min);
        return new RoomsAndCorridors(new RoomsAndCorridors.Settings(base.minRooms(), base.maxRooms(), min, max,
                ROOM_ATTEMPTS));
    }

    /** The fewest cells across a room (today's smallest, 2.4 m of 0.8 m cells, is three). */
    private static final double ROOM_CELLS = 2.0;

    /**
     * Caves: the drawn {@code fill}, and {@code minRoomy}, the cells a disc must reach, kept to
     * {@link #ROOMY_SHARE} of the level's cells (at most today's 40), since a small level has few cells to ask for:
     * the cells of the least {@code share} of its box the outline may cover ({@link Outline#leastShare}).
     */
    private static CaveGenerator caves(double fill, LevelShape shape, double share) {
        CaveGenerator.Settings base = CaveGenerator.Settings.DEFAULT;
        double cells = share * shape.width() * shape.height() / (shape.cellSide() * shape.cellSide());
        int roomy = (int) Math.max(1, Math.min(base.minRoomy(), Math.floor(ROOMY_SHARE * cells)));
        return new CaveGenerator(new CaveGenerator.Settings(fill, base.smoothing(), base.minRegion(), roomy,
                CAVE_ATTEMPTS));
    }

    /** How often a room that touches another is drawn again: today's 20 times five, as rooms are big for a small level. */
    private static final int ROOM_ATTEMPTS = 100;

    /** How often a cave is drawn again before giving up: today's 10 times four, as a level with few cells fails a draw more often. */
    private static final int CAVE_ATTEMPTS = 40;

    /** The share of a level's cells a cave must have a disc-sized way through; today's 40 of 675 is 6%. */
    private static final double ROOMY_SHARE = 0.06;

    private static final Openness ROOMS_OPENNESS = new Openness(LevelShape.ROOMS_MEAN, LevelShape.ROOMS_MIN,
            LevelShape.ROOMS_MAX, Levels::rooms);
    private static final Openness CAVES_OPENNESS = new Openness(LevelShape.FILL_MEAN,
            LevelShape.FILL_MIN, LevelShape.FILL_MAX, Levels::caves);
    private static final Openness MAZE_OPENNESS = new Openness(LevelShape.LOOPS_MEAN,
            LevelShape.LOOPS_MIN, LevelShape.LOOPS_MAX, Levels::maze);

    private static final Openness WALK_OPENNESS = new Openness(LevelShape.WALK_MEAN,
            LevelShape.WALK_MIN, LevelShape.WALK_MAX, Levels::walk);

    /** A drunkard's walk (#423) that opens {@code open} of the area it could. */
    private static DrunkardsWalkGenerator walk(double open, LevelShape shape, double share) {
        DrunkardsWalkGenerator.Settings base = DrunkardsWalkGenerator.Settings.DEFAULT;
        return new DrunkardsWalkGenerator(new DrunkardsWalkGenerator.Settings(open, base.walkers(), base.straightness()));
    }

    /** A maze (#422) whose chambers the tree didn't join are joined with probability {@code loops}. */
    private static MazeGenerator maze(double loops, LevelShape shape, double share) {
        return new MazeGenerator(new MazeGenerator.Settings(MazeGenerator.Settings.DEFAULT.chamber(), loops));
    }

    /** A level's tessellation, with any of its parameters that are drawn per level drawn from {@code chance}. */
    @FunctionalInterface
    private interface TessellationOf {
        Tessellation of(Chance chance);
    }

    /**
     * How likely each number of Lloyd relaxation rounds is for a Voronoi level (#424), indexed by the
     * rounds, 0 to 5: none leaves the raw Voronoi of uniform sites, chaotic, with many thin cells; more
     * rounds make the cells rounder and more even, near hexagonal. The most likely is 3, the rounds of
     * the levels that played well ({@link Tessellation.Voronoi#DEFAULT}).
     */
    public static final List<Double> RELAXATION_WEIGHTS = List.of(1.0, 1.0, 2.0, 3.0, 2.0, 1.0);

    /** A Voronoi tessellation of drawn rounds, a categorical by {@link #RELAXATION_WEIGHTS}. */
    private static Tessellation voronoi(Chance chance) {
        return new Tessellation.Voronoi(chance.categorical(RELAXATION_WEIGHTS));
    }

    /**
     * A way a level is made (#386): a tessellation, drawn after the openness ({@code tessellation}), and, from its
     * openness draw, a generator; named by the tessellation's type ({@code name}), or with the generator's after it
     * when the tessellation has another way ({@code squares-maze}, {@code voronoi-drunkards-walk}). The level's log describes both as
     * {@code {type, params}}, from them.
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

    /** The ways a level is made, in the order the strategy draw indexes them. */
    private static final List<Strategy> WAYS = List.of(
            Strategy.fixed(new Tessellation.Squares(), ROOMS_OPENNESS, 1.0),
            new Strategy(Tessellation.Voronoi.DEFAULT.type(), Levels::voronoi, CAVES_OPENNESS, 2.0),
            Strategy.fixed(Tessellation.Penrose.DEFAULT, CAVES_OPENNESS, 1.0),
            Strategy.fixed(new Tessellation.Hexagons(), CAVES_OPENNESS, 1.0),
            Strategy.fixed(new Tessellation.Rhombille(), CAVES_OPENNESS, 1.0),
            Strategy.maze(new Tessellation.Squares(), 1.0),
            Strategy.maze(new Tessellation.Rhombille(), 1.0),
            new Strategy(Tessellation.Voronoi.DEFAULT.type() + "-drunkards-walk", Levels::voronoi, WALK_OPENNESS, 1.0));

    /** The ways' names, in the order the strategy draw indexes them. */
    public static final List<String> STRATEGIES = WAYS.stream().map(Strategy::name).toList();

    /** How likely each way is, in the order of {@link #STRATEGIES}: Voronoi caves, the best liked, twice the others. */
    public static final List<Double> STRATEGY_WEIGHTS = WAYS.stream().map(Strategy::weight).toList();

    /**
     * The shapes a level may have (#387), in the order the outline draw indexes them:
     * a regular polygon of 3 to 8 sides stretched to its box (4 sides is the whole box), or a
     * star-shaped polygon in it, mostly not convex. The walls on its edge are
     * bedrock ({@link Materials#BEDROCK}).
     */
    private static final List<Outline> OUTLINES = List.of(Outline.Polygon.DEFAULT, Outline.Star.DEFAULT);

    /** The mouse's controller, which its species names: the microbe service. */
    public static final Controller MICROBE = new Controller.Service("microbe");

    private Levels() {
    }

    /**
     * A generated level: its {@code width} and {@code height} (the box [0, width) x [0, height), in metres) and
     * {@code cellSide} (#395), the {@code passage} its ways were made for ({@link Area#passage}), the
     * {@code material} its walls are made of, its walls (without ids), its
     * {@code cells} (with their ids; the walls keep their own polygons until the client draws cells, #354), the
     * stairs up (at {@code up}, where a traveller arrives, leading nowhere yet) and down, its mobs (without ids),
     * the {@code finds} on its floor (their stashes without ids), and how it was made: the {@code tessellation} and {@code generator}, each {@code {type,
     * params}} (docs/log.md, {@code snapshot}), and the {@code floor}.
     */
    public record Level(int depth, double width, double height, double cellSide, double passage, Material material,
            List<Entity> walls, List<Cell> cells, Position up, Entity upStairs,
            Entity downStairs, List<Inhabitant> mobs, List<FilledStash> finds,
            Map<String, Object> tessellation, Map<String, Object> generator, Map<String, Object> outline,
            Floor floor) {

        public Level {
            walls = List.copyOf(walls);
            cells = List.copyOf(cells);
            mobs = List.copyOf(mobs);
            finds = List.copyOf(finds);
        }

        /** The area, at time 0, with no one to act. */
        public Area area() {
            return Levels.area(depth).withPassage(passage).withFloor(floor);
        }

        /**
         * The stairs back up, leading to {@code toStairs}, an entity id in {@code toArea}, the level above
         * (both null: nowhere).
         */
        public Entity stairsUp(String toStairs, String toArea) {
            return ((Stairs) upStairs).withTo(toStairs, toArea);
        }

        /** The stairs down, leading nowhere until someone takes them (the level below is made then). */
        public Entity stairsDown() {
            return downStairs;
        }
    }

    /**
     * The level at {@code depth}, every choice drawn from {@code rng}, none logged: the way it is
     * made and its wall material ({@link MaterialDraws#wall}), its width and height, the species of its mobs
     * ({@link Population#draw}), its cell side for the biggest of them ({@link LevelShape}), its outline and openness, a
     * Voronoi level's relaxation rounds, then the layout, the stairs' masses, and each mob made and placed
     * ({@link Population#settle}), its floor, and last the finds that
     * lie on it ({@link Finds#scatter}). The main dungeon's mobs and items, at full size.
     */
    public static Level make(int depth, RandomGenerator rng) {
        return make(depth, rng, LevelShape.Ranges.FULL, SpawnTable.of(SpawnTable.DUNGEON));
    }

    /**
     * {@link #make(int, RandomGenerator)} with the size and cell side drawn from {@code ranges} and the mobs and
     * finds from {@code spawnTable}.
     */
    public static Level make(int depth, RandomGenerator rng, LevelShape.Ranges ranges, SpawnTable spawnTable) {
        Chance chance = new Chance(rng);
        Strategy way = WAYS.get(chance.categorical(STRATEGY_WEIGHTS));
        Material material = MaterialDraws.wall(chance);
        LevelShape.Box box = ranges.box(chance);
        Population population = Population.draw(spawnTable, depth, box, ranges, rng);
        double passerRadius = population.passerRadius(PASSER_RADIUS);
        LevelShape shape = box.shape(chance, passerRadius, ranges);
        Outline outline = OUTLINES.get(chance.index(OUTLINES.size()));
        Generator generator = way.openness().generator().of(way.openness().draw(chance), shape,
                outline.leastShare());
        Tessellation tessellation = way.tessellation().of(chance);
        Layout layout = WorldGen.make(new WorldGen.Frame(shape.width(), shape.height(), shape.cellSide(), outline),
                passerRadius, tessellation, generator, rng);
        Entity up = varied(Stairs.up("stairs up").withPosition(layout.up()), rng);
        Entity down = varied(Stairs.down("stairs down").withPosition(layout.down()), rng);
        List<Inhabitant> mobs = population.settle(layout, PASSER_RADIUS, rng);
        Floor floor = Floor.values()[chance.index(Floor.values().length)];
        List<FilledStash> finds = new Finds(spawnTable, depth).scatter(box, layout, rng);
        return new Level(depth, shape.width(), shape.height(), shape.cellSide(), passerRadius, material,
                layout.walls(material, Materials.get(Materials.BEDROCK)),
                layout.cells(), layout.up(), up, down, mobs, finds,
                typed(tessellation.type(), tessellation.params(shape.width(), shape.height(), shape.cellSide())),
                typed(generator.type(), generator.params(passerRadius + WorldGen.MARGIN)),
                typed(outline.type(), outline.params()),
                floor);
    }

    /** {@code entity} with its mass varied around its prototype's. */
    private static Entity varied(Entity entity, RandomGenerator rng) {
        return entity.withMass(Draws.vary(rng, entity.mass(), Draws.VARIATION).value());
    }

    /** {@code {type, params}}, in that order. */
    private static Map<String, Object> typed(String type, Map<String, Object> params) {
        Map<String, Object> typed = new LinkedHashMap<>();
        typed.put("type", type);
        typed.put("params", Collections.unmodifiableMap(params));
        return Collections.unmodifiableMap(typed);
    }

    /** A level's area at {@code depth}, at area time 0, with no one to act. */
    public static Area area(int depth) {
        return new Area("Level " + (depth + 1), 0.0, depth, null, List.of());
    }

    /** A mouse at {@code position}, as its prototype is. */
    public static Entity mouse(Position position) {
        return Prototypes.get("mouse").withPosition(position);
    }
}
