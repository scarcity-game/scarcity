package com.pessimisticit.scarcity.world;

import com.pessimisticit.scarcity.resourcemodel.ResourceStore;
import com.pessimisticit.scarcity.world.model.Area;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Game;
import com.pessimisticit.scarcity.world.model.Item;
import com.pessimisticit.scarcity.world.model.Material;
import com.pessimisticit.scarcity.world.model.MaterialPatterns;
import com.pessimisticit.scarcity.world.model.Materials;
import com.pessimisticit.scarcity.world.model.Position;
import com.pessimisticit.scarcity.world.model.Prototypes;
import com.pessimisticit.scarcity.world.model.Turn;
import com.pessimisticit.scarcity.world.model.WorldJson;
import com.pessimisticit.scarcity.world.seed.IdBlock;
import java.util.List;

/**
 * The hand-built room most tests play in: 10 m x 8 m inside four granite walls, with a statue in the middle and a
 * hermit who carries pebbles and is up from time 0. It has no cells and draws nothing, so it is always the same.
 */
public final class TestRoom {

    public static final String GAME = "game:00000000-0000-4000-8000-000000000001";
    public static final String AREA = "area:00000000-0000-4000-8000-000000000002";
    public static final String STATUE = "entity:00000000-0000-4000-8000-000000000003";
    public static final String HERMIT = "entity:00000000-0000-4000-8000-000000000004";

    private static final String PEBBLES = "item:00000000-0000-4000-8000-000000000008";
    private static final IdBlock WALLS = new IdBlock(0x21);

    private static final double WIDTH = 10.0;
    private static final double HEIGHT = 8.0;
    private static final double THICKNESS = 0.5;

    private TestRoom() {
    }

    /** Creates it in {@code store}. */
    static void create(ResourceStore store) {
        Entity hermit = WorldJson.MODEL.fromJson("""
                {"resourceKind":"entity","entityKind":"npc","prototype":"hermit","name":"hermit",\
                "category":"humanoid","position":{"x":8.0,"y":4.0},"mass":70000.0,"speed":1.0,"vision":10.0,\
                "radius":0.3,"overlap":false,"damageable":false,"actions":["step","wait","throw"],\
                "controller":{"kind":"service","principal":"hermit"}}""", Entity.class).withId(HERMIT);
        store.create(new Game("Test area", MaterialPatterns.fallback()).withId(GAME), null);
        store.create(new Area("Test room", 0.0, 0, new Turn(HERMIT, hermit.controller(), 0.0), List.of()).withId(AREA),
                GAME);
        store.create(Prototypes.standard().get("statue").withPosition(new Position(5.0, 4.0)).withId(STATUE), AREA);
        store.create(hermit, AREA);
        store.create(WorldJson.MODEL.fromJson("""
                {"resourceKind":"item","prototype":"pebble","name":"pebble","measure":"count","count":500.0,\
                "mass":15000.0}""", Item.class).withId(PEBBLES), HERMIT);
        List<Entity> walls = List.of(
                wall(-THICKNESS, -THICKNESS, WIDTH + THICKNESS, 0.0),
                wall(-THICKNESS, HEIGHT, WIDTH + THICKNESS, HEIGHT + THICKNESS),
                wall(-THICKNESS, -THICKNESS, 0.0, HEIGHT + THICKNESS),
                wall(WIDTH, -THICKNESS, WIDTH + THICKNESS, HEIGHT + THICKNESS));
        for (int i = 0; i < walls.size(); i++) {
            store.create(walls.get(i).withId(WALLS.id(i)), AREA);
        }
    }

    private static Entity wall(double x0, double y0, double x1, double y1) {
        Material granite = Materials.standard().get("granite");
        return granite.wall(List.of(
                new Position(x0, y0), new Position(x1, y0), new Position(x1, y1), new Position(x0, y1)));
    }
}
