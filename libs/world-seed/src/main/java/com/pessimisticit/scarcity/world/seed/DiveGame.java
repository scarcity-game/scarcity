package com.pessimisticit.scarcity.world.seed;

import com.pessimisticit.scarcity.world.model.Area;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Game;
import com.pessimisticit.scarcity.world.model.GameSeed;
import com.pessimisticit.scarcity.world.model.Ids;
import com.pessimisticit.scarcity.world.model.Owner;
import com.pessimisticit.scarcity.world.model.ResourceKind;
import com.pessimisticit.scarcity.world.model.Turn;
import com.pessimisticit.scarcity.world.model.WorldJson;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.Comparator;
import java.util.List;
import java.util.random.RandomGenerator;

/**
 * The dive game's fresh states (#172, #311): a generated depth 0
 * {@link Levels level} with stairs up and down, its mobs and the diver
 * ({@code seed/diver.json}) on the stairs up, which the {@code diver} service
 * controls and which is up from time 0. Levels below are made the same way.
 *
 * <p>The seeder makes one with the fixed ids of {@code WorldIds}; a user makes more ({@link #make}, the {@code dive}
 * profile of {@code POST /games}, #504), with new ids, which they own.
 */
public final class DiveGame {

    /** The profile's name in {@code POST /games}. */
    public static final String PROFILE = "dive";

    private DiveGame() {
    }

    /**
     * A new dive game: its game, owned by {@code owner}, with a seed drawn from {@code rng} ({@code build} the
     * server's git sha); depth 0 made from {@code level}, the diver up on its stairs up and the mobs pending; every
     * id new, drawn from {@code rng}.
     */
    public record Dive(Game game, Area area, Entity stairsUp, Entity stairsDown, Entity diver, List<Inhabitant> mobs,
            List<Entity> walls, Levels.Level level) {

        public Dive {
            mobs = List.copyOf(mobs);
            walls = List.copyOf(walls);
        }
    }

    /** {@link Dive}'s fresh game, made by {@code owner}. */
    public static Dive make(Owner owner, Levels.Level level, RandomGenerator rng, String build) {
        Game game = game(GameSeed.draw(rng, build)).withOwner(owner).withId(Ids.newId(ResourceKind.GAME, rng));
        Entity diver = diver(level).withId(Ids.newId(ResourceKind.ENTITY, rng));
        List<Inhabitant> mobs = level.mobs().stream().map(mob -> mob.withId(Ids.newId(ResourceKind.ENTITY, rng)))
                .toList();
        Area area = area(diver, mobs).withId(Ids.newId(ResourceKind.AREA, rng));
        List<Entity> walls = level.walls().stream().map(wall -> wall.<Entity>withId(Ids.newId(ResourceKind.ENTITY, rng)))
                .toList();
        return new Dive(game, area, level.stairsUp(null, null).withId(Ids.newId(ResourceKind.ENTITY, rng)),
                level.stairsDown().withId(Ids.newId(ResourceKind.ENTITY, rng)), diver, mobs, walls, level);
    }

    /** The game made from {@code seed}: its material patterns are drawn from it. */
    public static Game game(GameSeed seed) {
        return new Game("Dive game", seed);
    }

    /** Depth 0's area, with {@code diver} up and the {@code mobs} pending: all idle since 0, so in the order of their ids. */
    static Area area(Entity diver, List<Inhabitant> mobs) {
        Area level = Levels.area(0);
        return new Area(level.name(), level.time(), level.depth(),
                new Turn(diver.id(), diver.controller(), 0.0),
                mobs.stream().map(Inhabitant::creature).sorted(Comparator.comparing(Entity::id))
                        .map(mob -> new Turn(mob.id(), mob.controller(), 0.0)).toList());
    }

    /** The diver as {@code seed/diver.json} has it, with no position. */
    public static Entity diver() {
        String path = "/seed/diver.json";
        try (InputStream in = DiveGame.class.getResourceAsStream(path)) {
            if (in == null) {
                throw new IllegalStateException("missing resource " + path);
            }
            return WorldJson.fromJson(new String(in.readAllBytes(), StandardCharsets.UTF_8), Entity.class);
        } catch (IOException e) {
            throw new UncheckedIOException(path, e);
        }
    }

    /** The diver on {@code level}'s stairs up, where a traveller would arrive. */
    public static Entity diver(Levels.Level level) {
        return diver().withPosition(level.up());
    }
}
