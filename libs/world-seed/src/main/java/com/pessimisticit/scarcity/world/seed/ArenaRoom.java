package com.pessimisticit.scarcity.world.seed;

import com.pessimisticit.scarcity.world.gen.Layout;
import com.pessimisticit.scarcity.world.gen.OpenGenerator;
import com.pessimisticit.scarcity.world.gen.Outline;
import com.pessimisticit.scarcity.world.gen.Recorder;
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
 * The arena's room: hexagonal cells of side {@link ArenaGame#CELL_SIDE} in a regular {@link ArenaGame#SIDES}-gon
 * ({@link Outline.Polygon} of those sides, filling a {@link ArenaGame#BOX} square from the origin), every cell
 * floor but the ring on its edge ({@link OpenGenerator}), whose walls are bedrock. Its {@code walls} have no ids;
 * {@code draws} are the outline's and the hexagons' (the cells' ids come from the same source, undrawn).
 */
record ArenaRoom(List<Entity> walls, List<Cell> cells, List<Recorder.Named> draws) {

    static final Tessellation TESSELLATION = new Tessellation.Hexagons();

    private static final OpenGenerator GENERATOR = new OpenGenerator();

    ArenaRoom {
        walls = List.copyOf(walls);
        cells = List.copyOf(cells);
        draws = List.copyOf(draws);
    }

    /** The room, its choices drawn from {@code rng}. */
    static ArenaRoom make(RandomGenerator rng) {
        Layout layout = WorldGen.make(new WorldGen.Frame(ArenaGame.BOX, ArenaGame.BOX, ArenaGame.CELL_SIDE,
                new Outline.Polygon(ArenaGame.SIDES, ArenaGame.SIDES)), ArenaGame.PASSER_RADIUS, TESSELLATION,
                GENERATOR, rng);
        // Every wall is on the edge, so bedrock: the granite is for any that were not.
        List<Entity> walls = layout.walls(Materials.get(Rooms.MATERIAL), Materials.get(Materials.BEDROCK));
        return new ArenaRoom(walls, layout.cells(), layout.draws());
    }

    /** How the room is made, for the area's first log entry: its {@code tessellation} and {@code generator}, each {@code {type, params}}. */
    static void describe(Map<String, Object> generation) {
        generation.put("tessellation", typed(TESSELLATION.type(),
                TESSELLATION.params(ArenaGame.BOX, ArenaGame.BOX, ArenaGame.CELL_SIDE)));
        generation.put("generator", typed(GENERATOR.type(), GENERATOR.params(ArenaGame.PASSER_RADIUS + WorldGen.MARGIN)));
    }

    /** {@code {type, params}}, in that order. */
    private static Map<String, Object> typed(String type, Map<String, Object> params) {
        Map<String, Object> typed = new LinkedHashMap<>();
        typed.put("type", type);
        typed.put("params", Collections.unmodifiableMap(params));
        return Collections.unmodifiableMap(typed);
    }
}
