package com.pessimisticit.scarcity.world.seed;

import com.pessimisticit.scarcity.world.model.Area;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Game;
import com.pessimisticit.scarcity.world.model.GameSeed;
import com.pessimisticit.scarcity.world.model.Ids;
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

    private OrbiterGame() {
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
     * A new orbiter game, owned by {@code owner}, with a seed drawn from {@code rng} ({@code build} the server's git
     * sha); the orbiter up and the mice pending, at game time 0; every id new, drawn from {@code rng}.
     */
    public static Orbiter make(Owner owner, RandomGenerator rng, String build) {
        Game game = new Game("Orbiter game", GameSeed.draw(rng, build)).withOwner(owner)
                .withId(Ids.newId(ResourceKind.GAME, rng));
        Entity orbiter = TestArea.orbiter().withId(Ids.newId(ResourceKind.ENTITY, rng));
        List<Entity> mice = IntStream.range(0, TestArea.MICE.size())
                .mapToObj(index -> TestArea.mouse(index).<Entity>withId(Ids.newId(ResourceKind.ENTITY, rng))).toList();
        Area room = TestArea.area();
        Area area = new Area(room.name(), room.time(), room.depth(), new Turn(orbiter.id(), orbiter.controller(), 0.0),
                mice.stream().map(mouse -> new Turn(mouse.id(), Levels.MICROBE, 0.0)).toList())
                .withId(Ids.newId(ResourceKind.AREA, rng));
        Entity pillar = TestArea.pillar().withId(Ids.newId(ResourceKind.ENTITY, rng));
        List<Entity> walls = TestArea.walls().stream().map(wall -> wall.<Entity>withId(Ids.newId(ResourceKind.ENTITY, rng)))
                .toList();
        Item pebbles = TestArea.pebbles().withId(Ids.newId(ResourceKind.ITEM, rng));
        return new Orbiter(game, area, pillar, orbiter, pebbles, mice, walls);
    }
}
