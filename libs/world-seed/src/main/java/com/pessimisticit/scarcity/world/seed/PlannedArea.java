package com.pessimisticit.scarcity.world.seed;

import com.pessimisticit.scarcity.world.gen.DrawnMap;
import com.pessimisticit.scarcity.world.gen.Layout;
import com.pessimisticit.scarcity.world.gen.Tessellation;
import com.pessimisticit.scarcity.world.model.Draws;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Item;
import com.pessimisticit.scarcity.world.model.Materials;
import com.pessimisticit.scarcity.world.model.Position;
import com.pessimisticit.scarcity.world.model.ResourceKind;
import com.pessimisticit.scarcity.world.model.Scenery;
import com.pessimisticit.scarcity.world.model.Stairs;
import com.pessimisticit.scarcity.world.model.rules.FloorPlan;
import com.pessimisticit.scarcity.world.model.rules.SpawnTable;
import com.pessimisticit.scarcity.world.seed.GeneratedAreas.GeneratedArea;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.random.RandomGenerator;

/**
 * Makes a crafted floor from its {@link FloorPlan}: always the same but for what every made thing varies in, the kits
 * of its mobs and the items its plan leaves open.
 */
record PlannedArea(SpawnTable spawnTable, int depth) {

    private static final List<Tessellation> TILES = List.of(new Tessellation.Squares(), new Tessellation.Hexagons(),
            new Tessellation.Rhombille(), Tessellation.Penrose.DEFAULT, Tessellation.Voronoi.DEFAULT);

    /** Draws, in this order: the cells' ids, the stairs' mass, then what is at each mark, by the marks' characters. */
    GeneratedArea make(RandomGenerator rng) {
        FloorPlan plan = spawnTable.dungeonBranch().plan();
        Tessellation tiles = TILES.stream().filter(each -> each.type().equals(plan.tiles())).findFirst().orElseThrow();
        DrawnMap drawn = new DrawnMap(plan.rows(), FloorPlan.ROCK, tiles, plan.side());
        Layout layout = drawn.layout(FloorPlan.UP, rng);
        Population population = new Population(spawnTable, depth,
                plan.all(FloorPlan.Mob.class).stream().map(FloorPlan.Mob::variant).toList());
        double passage = population.passerRadius(GeneratedAreas.PASSER_RADIUS);
        Furnishing furnishing = new Furnishing(spawnTable, passage);
        List<Stairs> up = List.of(varied(rng, Stairs.up("stairs up"), layout.up()));
        List<Inhabitant> mobs = new ArrayList<>();
        List<FilledStash> finds = new ArrayList<>();
        List<Entity> scenery = new ArrayList<>();
        new TreeMap<>(plan.marks()).forEach((mark, what) -> drawn.marked(mark).forEach(at -> {
            switch (what) {
                case FloorPlan.Mob mob -> mobs.add(population.at(mob.variant(), at, rng));
                case FloorPlan.Lying lying -> finds.add(FilledStash.at(at, List.of(found(lying, rng))));
                case FloorPlan.Furniture furniture ->
                        scenery.add(furnishing.at(Scenery.of(furniture.scenery()), layout, at, rng));
            }
        }));
        return new GeneratedArea(depth, drawn.width(), drawn.height(), plan.side(),
                passage, Materials.standard().get(plan.wall()),
                layout.cellWalls(Materials.standard().get(plan.wall()), Materials.standard().get(Materials.BEDROCK)),
                layout.cells(), up, List.of(), mobs, finds, scenery,
                GeneratedAreas.typed(tiles.type(), tiles.params(drawn.width(), drawn.height(), plan.side())),
                GeneratedAreas.typed("plan", Map.of("name", spawnTable.dungeonBranch().name())),
                GeneratedAreas.typed("box", Map.of()), plan.floor(), spawnTable.dungeonBranch().areaName(depth),
                spawnTable.dungeonBranch().name());
    }

    private Item found(FloorPlan.Lying lying, RandomGenerator rng) {
        return spawnTable.treasure(rng, depth, lying.treasure()).withId(ResourceKind.ITEM.newId(rng));
    }

    /** {@code stairs} at {@code position}, with their mass varied around their prototype's. */
    static Stairs varied(RandomGenerator rng, Stairs stairs, Position position) {
        return (Stairs) stairs.withPosition(position)
                .withMass(new Draws(rng).vary(stairs.mass(), Draws.VARIATION).value());
    }
}
