package com.pessimisticit.scarcity.world.seed;

import com.pessimisticit.scarcity.world.gen.Layout;
import com.pessimisticit.scarcity.world.gen.OpenGenerator;
import com.pessimisticit.scarcity.world.gen.Outline;
import com.pessimisticit.scarcity.world.gen.Tessellation;
import com.pessimisticit.scarcity.world.gen.WorldGen;
import com.pessimisticit.scarcity.world.model.Cell;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Materials;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.random.RandomGenerator;

/**
 * The arena's room: hexagonal cells of the side its {@link CreatureSet} needs ({@link CreatureSet#cellSide})
 * in a regular {@link ArenaGame#SIDES}-gon ({@link Outline.Polygon} of those sides, filling a
 * {@link ArenaGame#BOX} square from the origin), every cell floor but the ring on its edge
 * ({@link OpenGenerator}), whose walls are bedrock. Its {@code walls} have no ids.
 */
record ArenaRoom(List<Entity> walls, List<Cell> cells) {

    static final Tessellation TESSELLATION = new Tessellation.Hexagons();

    private static final OpenGenerator GENERATOR = new OpenGenerator();

    ArenaRoom {
        walls = List.copyOf(walls);
        cells = List.copyOf(cells);
    }

    /** The room for {@code creatures}, its choices drawn from {@code rng}. */
    static ArenaRoom make(CreatureSet creatures, RandomGenerator rng) {
        Layout layout = new WorldGen(TESSELLATION, GENERATOR).make(new WorldGen.Frame(ArenaGame.BOX, ArenaGame.BOX,
                creatures.cellSide(), new Outline.Polygon(ArenaGame.SIDES, ArenaGame.SIDES)), creatures.radius(), rng);
        // Every wall is on the edge, so bedrock: the granite is for any that were not.
        List<Entity> walls = layout.cellWalls(
                Materials.standard().get(Room.MATERIAL), Materials.standard().get(Materials.BEDROCK));
        return new ArenaRoom(walls, layout.cells());
    }

    /**
     * How the room is made, for the area's first log entry: its {@code tessellation} and {@code generator}, each
     * {@code {type, params}}.
     */
    static void describe(Map<String, Object> generation, CreatureSet creatures) {
        generation.put("tessellation", typed(TESSELLATION.type(),
                TESSELLATION.params(ArenaGame.BOX, ArenaGame.BOX, creatures.cellSide())));
        generation.put("generator", typed(GENERATOR.type(), GENERATOR.params(creatures.radius() + WorldGen.MARGIN)));
    }

    /** {@code {type, params}}, in that order. */
    private static Map<String, Object> typed(String type, Map<String, Object> params) {
        Map<String, Object> typed = new LinkedHashMap<>();
        typed.put("type", type);
        typed.put("params", Collections.unmodifiableMap(params));
        return Collections.unmodifiableMap(typed);
    }
}
