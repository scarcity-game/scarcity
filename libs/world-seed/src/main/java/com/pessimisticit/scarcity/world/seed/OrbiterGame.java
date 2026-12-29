package com.pessimisticit.scarcity.world.seed;

import com.pessimisticit.scarcity.world.model.Area;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Game;
import com.pessimisticit.scarcity.world.model.GameSeed;
import com.pessimisticit.scarcity.world.model.Item;
import com.pessimisticit.scarcity.world.model.Owner;
import com.pessimisticit.scarcity.world.model.ResourceKind;
import com.pessimisticit.scarcity.world.model.Turn;
import java.util.List;
import java.util.random.RandomGenerator;
import java.util.stream.IntStream;

/**
 * An orbiter game a user makes (#576, the {@code orbiter} profile of {@code POST /games}): the {@link TestArea test
 * area}'s room, pillar, orbiter and mice, every id new, owned by its maker. {@code orbital} plays the orbiter until it
 * stops at its last game time; {@code microbe} plays the mice.
 */
public final class OrbiterGame {

    /** The profile's name in {@code POST /games}. */
    public static final String PROFILE = "orbiter";

    private final String build;

    /** Orbiter games made by the server of git sha {@code build}. */
    public OrbiterGame(String build) {
        this.build = build;
    }

    /** A made orbiter game: its game and area, the area's entities, and the pebbles the orbiter carries. */
    public record Orbiter(Game game, Area area, Entity pillar, Entity orbiter, Item pebbles, List<Entity> mice,
            List<Entity> walls) {

        public Orbiter {
            mice = List.copyOf(mice);
            walls = List.copyOf(walls);
        }
    }

    /**
     * A new orbiter game, owned by {@code owner}, with a seed drawn from {@code rng}; the orbiter up and the mice
     * pending, at game time 0; every id new, drawn from {@code rng}.
     */
    public Orbiter make(Owner owner, RandomGenerator rng) {
        Game game = new Game("Orbiter game", GameSeed.draw(rng, build)).withOwner(owner)
                .withId(ResourceKind.GAME.newId(rng));
        Entity orbiter = TestArea.standard().orbiter().withId(ResourceKind.ENTITY.newId(rng));
        List<Entity> mice = IntStream.range(0, TestArea.MICE.size())
                .mapToObj(index -> TestArea.standard().mouse(index).<Entity>withId(ResourceKind.ENTITY.newId(rng)))
                .toList();
        Area room = TestArea.standard().area();
        Area area = new Area(room.name(), room.time(), room.depth(), new Turn(orbiter.id(), orbiter.controller(), 0.0),
                mice.stream().map(mouse -> new Turn(mouse.id(), TestArea.MICROBE, 0.0)).toList())
                .withId(ResourceKind.AREA.newId(rng));
        Entity pillar = TestArea.standard().pillar().withId(ResourceKind.ENTITY.newId(rng));
        List<Entity> walls = TestArea.standard().walls().stream()
                .map(wall -> wall.<Entity>withId(ResourceKind.ENTITY.newId(rng)))
                .toList();
        Item pebbles = TestArea.standard().pebbles().withId(ResourceKind.ITEM.newId(rng));
        return new Orbiter(game, area, pillar, orbiter, pebbles, mice, walls);
    }
}
