package com.pessimisticit.scarcity.world.seed;

import com.pessimisticit.scarcity.world.model.Area;
import com.pessimisticit.scarcity.world.model.Controller;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Game;
import com.pessimisticit.scarcity.world.model.Item;
import com.pessimisticit.scarcity.world.model.MaterialPatterns;
import com.pessimisticit.scarcity.world.model.Position;
import com.pessimisticit.scarcity.world.model.Prototypes;
import com.pessimisticit.scarcity.world.model.Turn;
import com.pessimisticit.scarcity.world.model.WorldJson;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.List;

/**
 * The test area's fresh states: a 10x8 room at game time 0 inside granite walls, the pillar (the
 * {@code pillar} prototype, granite, its mass derived) and the orbiter ({@code seed/orbiter.json}),
 * which {@code orbital} controls and which is up from time 0. The game is built by hand, so it
 * draws nothing: its material patterns are each material's first ({@link MaterialPatterns#fallback}).
 */
public final class TestArea {

    /** The mouse's controller, which its species names: the microbe service. */
    static final Controller MICROBE = new Controller.Service("microbe");

    /** The room's width and height. */
    public static final double WIDTH = 10.0;
    public static final double HEIGHT = 8.0;

    /** Where the pillar stands. */
    public static final Position PILLAR = new Position(5.0, 4.0);

    /** Where the mice start; they may go anywhere and collide with the orbiter (collisions over time are the point). */
    public static final List<Position> MICE = List.of(
            new Position(1.0, 1.0), new Position(9.0, 1.0), new Position(9.0, 7.0));

    private static final TestArea STANDARD = new TestArea();

    private final Entity orbiter;
    private final Item pebbles;

    private TestArea() {
        this.orbiter = load("orbiter", Entity.class);
        this.pebbles = load("pebbles", Item.class);
    }

    /** The test area, its orbiter and pebbles read once. */
    public static TestArea standard() {
        return STANDARD;
    }

    public Game game() {
        return new Game("Test area", MaterialPatterns.fallback());
    }

    public Area area() {
        return new Area("Test room", 0.0, 0,
                new Turn(WorldIds.ORBITER, orbiter().controller(), 0.0),
                List.of(new Turn(WorldIds.MOUSE_1, MICROBE, 0.0),
                        new Turn(WorldIds.MOUSE_2, MICROBE, 0.0),
                        new Turn(WorldIds.MOUSE_3, MICROBE, 0.0)));
    }

    /** The four granite walls around the room (#296). */
    public List<Entity> walls() {
        return new Room(WIDTH, HEIGHT).walls();
    }

    public Entity pillar() {
        return Prototypes.standard().get("pillar").withPosition(PILLAR);
    }

    public Entity orbiter() {
        return orbiter;
    }

    /** The stack of pebbles the orbiter carries, all it has to throw. */
    public Item pebbles() {
        return pebbles;
    }

    /** The {@code index}th mouse (0 to 2), controlled by {@code microbe}. */
    public Entity mouse(int index) {
        return Prototypes.standard().get("mouse").withPosition(MICE.get(index));
    }

    private static <T> T load(String name, Class<T> type) {
        String path = "/seed/" + name + ".json";
        try (InputStream in = TestArea.class.getResourceAsStream(path)) {
            if (in == null) {
                throw new IllegalStateException("missing resource " + path);
            }
            return WorldJson.MODEL.fromJson(new String(in.readAllBytes(), StandardCharsets.UTF_8), type);
        } catch (IOException e) {
            throw new UncheckedIOException(path, e);
        }
    }
}
