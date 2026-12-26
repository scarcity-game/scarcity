package com.pessimisticit.scarcity.world.seed;

import com.pessimisticit.scarcity.world.model.Creature;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Game;
import com.pessimisticit.scarcity.world.model.GameSeed;
import com.pessimisticit.scarcity.world.model.Owner;
import com.pessimisticit.scarcity.world.model.ResourceKind;
import com.pessimisticit.scarcity.world.model.WorldJson;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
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

    private final String build;

    /** Dive games made by the server of git sha {@code build}. */
    public DiveGame(String build) {
        this.build = build;
    }

    /**
     * A new dive game made by {@code owner}, its seed drawn from {@code rng}, then
     * every id; the diver is up on {@code level}'s stairs up.
     */
    public DungeonStart make(Owner owner, Levels.Level level, RandomGenerator rng) {
        Game game = game(GameSeed.draw(rng, build)).withOwner(owner).withId(ResourceKind.GAME.newId(rng));
        Creature diver = (Creature) diver(level).<Entity>withId(ResourceKind.ENTITY.newId(rng));
        return DungeonStart.begin(game, new Inhabitant(diver, List.of()), level, rng);
    }

    /** The game made from {@code seed}: its material patterns are drawn from it. */
    public Game game(GameSeed seed) {
        return new Game("Dive game", seed);
    }

    /** The diver as {@code seed/diver.json} has it, with no position. */
    public static Entity diver() {
        String path = "/seed/diver.json";
        try (InputStream in = DiveGame.class.getResourceAsStream(path)) {
            if (in == null) {
                throw new IllegalStateException("missing resource " + path);
            }
            return WorldJson.MODEL.fromJson(new String(in.readAllBytes(), StandardCharsets.UTF_8), Entity.class);
        } catch (IOException e) {
            throw new UncheckedIOException(path, e);
        }
    }

    /** The diver on {@code level}'s stairs up, where a traveller would arrive. */
    public static Entity diver(Levels.Level level) {
        return diver().withPosition(level.up());
    }
}
