package com.pessimisticit.scarcity.world.seed;

import com.pessimisticit.scarcity.world.model.Controller;
import com.pessimisticit.scarcity.world.model.Game;
import com.pessimisticit.scarcity.world.model.GameSeed;
import com.pessimisticit.scarcity.world.model.Ids;
import com.pessimisticit.scarcity.world.model.Owner;
import com.pessimisticit.scarcity.world.model.ResourceKind;
import com.pessimisticit.scarcity.world.model.character.CharacterChoice;
import com.pessimisticit.scarcity.world.model.character.Characters;
import java.util.random.RandomGenerator;

/**
 * The descent (#1508), the default game, made from the {@code descent} profile: the user's character ({@link Characters})
 * goes down generated levels, whose mobs come from the main dungeon's spawn table, until it dies, which ends the game.
 */
public final class DescentGame {

    /** The profile's name. */
    public static final String PROFILE = "descent";

    private final Characters characters;

    /** Descents whose characters are made by {@code characters}. */
    public DescentGame(Characters characters) {
        this.characters = characters;
    }

    /** The profile's options: the user's {@code character}; null: the default one ({@link Characters#defaultChoice}). */
    public record Options(CharacterChoice character) {
    }

    /**
     * A new descent made by {@code owner}, who plays a character of their choice (its name, unless chosen, their
     * username), up on {@code level}'s stairs up. {@code rng} draws the game's seed ({@code build} the server's git sha) and id, the
     * character's id, the character ({@link Characters#make}), then the other ids.
     *
     * @throws IllegalArgumentException if the options' character names a race, class or background there isn't
     */
    public DungeonStart make(Options options, Owner owner, Levels.Level level, RandomGenerator rng, String build) {
        // The name is how the high scores know a descent (libs/world-db, GameScores).
        Game game = new Game("Descent", GameSeed.draw(rng, build)).withOwner(owner).withId(Ids.newId(ResourceKind.GAME, rng));
        CharacterChoice choice = options.character() == null ? characters.defaultChoice() : options.character();
        String playerId = Ids.newId(ResourceKind.ENTITY, rng);
        Characters.Character character = characters.make(choice, choice.nameOr(owner.username()), rng)
                .placed(playerId, level.up(), new Controller.User(owner.sub()));
        return DungeonStart.begin(game, new Inhabitant(character.player(), character.items()), level, rng);
    }
}
