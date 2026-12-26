package com.pessimisticit.scarcity.world.games;

import com.pessimisticit.scarcity.world.model.Owner;
import com.pessimisticit.scarcity.world.model.WorldJson;
import com.pessimisticit.scarcity.world.seed.DescentGame;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;

/** The {@code descent} profile (#1508): the user's character goes down generated levels until it dies. */
@Component
class DescentProfile implements GameProfile {

    /** Its options: the user's character. */
    record Options(CharacterForm.Options character) {
    }

    private final Games games;
    private final CharacterForm characterForm;

    DescentProfile(Games games, CharacterForm characterForm) {
        this.games = games;
        this.characterForm = characterForm;
    }

    @Override
    public String name() {
        return DescentGame.PROFILE;
    }

    @Override
    public Options options() {
        return new Options(characterForm.options());
    }

    @Override
    public Games.Made make(JsonNode options, Owner owner) {
        DescentGame.Options descentOptions = WorldJson.MODEL.fromJson(options, DescentGame.Options.class, "options");
        characterForm.check(descentOptions.character());
        return games.descent(descentOptions, owner);
    }
}
