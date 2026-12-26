package com.pessimisticit.scarcity.world.games;

import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Owner;
import com.pessimisticit.scarcity.world.model.Prototypes;
import com.pessimisticit.scarcity.world.model.WorldJson;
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

    /** Its options: which mobs, at most how many dens of each, and the user's character. */
    record Options(List<Mob> mobs, int maxDensPerMob, CharacterForm.Options character) {
    }

    private final Games games;
    private final CharacterForm characterForm;

    ArenaProfile(Games games, CharacterForm characterForm) {
        this.games = games;
        this.characterForm = characterForm;
    }

    @Override
    public String name() {
        return ArenaGame.PROFILE;
    }

    @Override
    public Options options() {
        List<Mob> mobs = ArenaGame.MOBS.stream().map(mob -> {
            Entity prototype = Prototypes.standard().get(mob);
            return new Mob(mob, prototype.name(), prototype.faction());
        }).toList();
        return new Options(mobs, ArenaGame.MAX_DENS_PER_MOB, characterForm.options());
    }

    @Override
    public Games.Made make(JsonNode options, Owner owner) {
        ArenaGame.Options arenaOptions = WorldJson.MODEL.fromJson(options, ArenaGame.Options.class, "options");
        characterForm.check(arenaOptions.character());
        return games.arena(arenaOptions, owner);
    }
}
