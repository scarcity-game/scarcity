package com.pessimisticit.scarcity.world.seed;

import com.pessimisticit.scarcity.world.gen.Chance;
import com.pessimisticit.scarcity.world.gen.Layout;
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
     * The ways an area is made, in the order the strategy draw indexes them: the last two have a part of another tiling
     * inlaid, an altar or a fortress (docs/areas.md, "Altars", "Fortresses"), and are only a branch's that has
     * furnishings for it.
     */
    private static final List<Strategy> WAYS = List.of(
            Strategy.fixed(new Tessellation.Squares(), Openness.ROOMS, 1.0),
            Strategy.VORONOI,
            Strategy.PENROSE,
            Strategy.fixed(new Tessellation.Hexagons(), Openness.CAVES, 1.0),
            Strategy.fixed(new Tessellation.Rhombille(), Openness.CAVES, 1.0),
            Strategy.maze(new Tessellation.Squares(), 1.0),
            Strategy.maze(new Tessellation.Rhombille(), 1.0),
            new Strategy(Tessellation.Voronoi.DEFAULT.type() + "-drunkards-walk", Strategy.DRAWN_VORONOI, Openness.WALK,
                    2.0),
            Strategy.fixed(new Tessellation.Rhombitrihexagonal(), Openness.CAVES, 1.0),
            Strategy.ALTAR,
            Strategy.FORTRESS);

    /** How likely each number of Lloyd relaxation rounds is for a Voronoi area (#424), indexed by the rounds, 0 to 5.
            */
    public static final List<Double> RELAXATION_WEIGHTS = Strategy.RELAXATION_WEIGHTS;

    /** The ways' names, in the order the strategy draw indexes them. */
    public static final List<String> STRATEGIES = WAYS.stream().map(Strategy::name).toList();

    /** How likely each way is, in the order of {@link #STRATEGIES}: about half are Voronoi, the best liked. */
    public static final List<Double> STRATEGY_WEIGHTS = WAYS.stream().map(Strategy::weight).toList();

    private final SpawnTable spawnTable;
    private final Grounds grounds;
    private final Map<Strategy, Double> ways;

    /** Areas sized from {@code ranges}, their mobs and finds from {@code spawnTable}. */
    public GeneratedAreas(AreaShape.Ranges ranges, SpawnTable spawnTable) {
        this.spawnTable = spawnTable;
        this.grounds = new Grounds(ranges, spawnTable);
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
            if (weight != null && furnished(way, branch)) {
                ways.put(way, weight);
            }
        }
        return ways;
    }

    /** Whether the branch has what an area of {@code way} is furnished with. */
    private static boolean furnished(Strategy way, DungeonBranch branch) {
        return (way != Strategy.ALTAR || !branch.altarFixtures().isEmpty())
                && (way != Strategy.FORTRESS || !branch.fortressFittings().isEmpty());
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
        Ground ground = grounds.roomy(way, depth, branch.isBottom(depth) ? new WorldGen.StairCount(ups, 1, 1)
                : new WorldGen.StairCount(ups, branch.minStairsDown() + wings.size(),
                        branch.maxStairsDown() + wings.size()), 1 + wings.size(), rng);
        AreaShape shape = ground.shape();
        Laying made = ground.laying();
        Layout layout = new OpenFloor(ground.paved()).withStairsAnywhere(
                new OpenFloor.Need(Math.max(STAIRS_CLEAR, ground.passerRadius() + WorldGen.MARGIN), Finds.APART), rng);
        List<Stairs> up = layout.ups().stream().map(at -> PlannedArea.varied(rng, Stairs.up("stairs up"), at)).toList();
        List<Stairs> down = branch.isBottom(depth) ? List.of() : down(depth, wings, layout.downs(), rng);
        List<Inhabitant> mobs = ground.population().settle(layout, PASSER_RADIUS, rng);
        InlaidSite site = ground.site();
        List<Floor> floors = site == null ? branch.floors()
                : branch.floors().stream().filter(each -> each != InlaidSite.FLOOR).toList();
        Floor floor = floors.get(chance.index(floors.size()));
        List<FilledStash> finds = new Finds(spawnTable, depth, promises).lie(ground.box(), layout, site, rng);
        List<Entity> there = Stream.<Entity>concat(mobs.stream().map(Inhabitant::creature),
                finds.stream().map(FilledStash::stash)).toList();
        List<Entity> scenery = new Furnishing(spawnTable, ground.passerRadius())
                .furnish(ground.box(), layout, there, site, rng);
        return new GeneratedArea(depth, shape.width(), shape.height(), shape.cellSide(), ground.passerRadius(),
                material, walls(site, layout, material),
                layout.cells(), up, down, guarded(ground, mobs, rng), finds, scenery,
                typed(made.tessellation().type(),
                        made.tessellation().params(shape.width(), shape.height(), shape.cellSide())),
                typed(made.generator().type(), made.generator().params(ground.passerRadius() + WorldGen.MARGIN)),
                typed(made.frame().outline().type(), made.frame().outline().params()),
                floor, branch.areaName(depth), branch.name());
    }

    private static List<Entity> walls(InlaidSite site, Layout layout, Material material) {
        Material edge = Materials.standard().get(Materials.BEDROCK);
        return site == null ? layout.cellWalls(material, edge) : site.walls(layout, material, edge);
    }

    /** {@code mobs}, and the guards of what the ground has inlaid, if anything. */
    private static List<Inhabitant> guarded(Ground ground, List<Inhabitant> mobs, RandomGenerator rng) {
        if (ground.site() == null) {
            return mobs;
        }
        return Stream.concat(mobs.stream(), ground.site().post(ground.population(), rng).stream()).toList();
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

    /** {@code {type, params}}, in that order. */
    static Map<String, Object> typed(String type, Map<String, Object> params) {
        Map<String, Object> typed = new LinkedHashMap<>();
        typed.put("type", type);
        typed.put("params", Collections.unmodifiableMap(params));
        return Collections.unmodifiableMap(typed);
    }
}
