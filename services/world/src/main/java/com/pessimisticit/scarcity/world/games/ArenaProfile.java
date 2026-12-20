package com.pessimisticit.scarcity.world.games;

import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Owner;
import com.pessimisticit.scarcity.world.model.Prototypes;
import com.pessimisticit.scarcity.world.model.WorldJson;
import com.pessimisticit.scarcity.world.model.WorldJsonException;
import com.pessimisticit.scarcity.world.model.character.CharacterChoice;
import com.pessimisticit.scarcity.world.model.character.Characters;
import com.pessimisticit.scarcity.world.seed.ArenaGame;
import java.util.List;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;

/** The {@code arena} profile (#449, #455): one room of dens whose mobs fight, the user's character among them. */
@Component
class ArenaProfile implements GameProfile {

    /** A mob an arena may use, as the form shows it. */
    record Mob(String prototype, String name, String faction) {
    }

    /** The races, classes and backgrounds a character may be made with, by name, and the one a user gets who picks none. */
    record CharacterOptions(List<String> races, List<String> characterClasses, List<String> backgrounds,
            CharacterChoice defaultChoice) {
    }

    /** Its options: which mobs, at most how many dens of each, and the user's character. */
    record Options(List<Mob> mobs, int maxDensPerMob, CharacterOptions character) {
    }

    private final Games games;
    private final Characters characters;

    ArenaProfile(Games games, Characters characters) {
        this.games = games;
        this.characters = characters;
    }

    @Override
    public String name() {
        return ArenaGame.PROFILE;
    }

    @Override
    public Options options() {
        List<Mob> mobs = ArenaGame.MOBS.stream().map(mob -> {
            Entity prototype = Prototypes.get(mob);
            return new Mob(mob, prototype.name(), prototype.faction());
        }).toList();
        return new Options(mobs, ArenaGame.MAX_DENS_PER_MOB, new CharacterOptions(characters.races(),
                characters.characterClasses(), characters.backgrounds(), characters.defaultChoice()));
    }

    @Override
    public Games.Made make(JsonNode options, Owner owner) {
        ArenaGame.Options arenaOptions = WorldJson.fromJson(options, ArenaGame.Options.class, "options");
        if (arenaOptions.character() != null) {
            try {
                characters.check(arenaOptions.character());
            } catch (IllegalArgumentException e) {
                throw new WorldJsonException("options at 'character': " + e.getMessage(), "character", e);
            }
        }
        return games.arena(arenaOptions, owner);
    }
}
