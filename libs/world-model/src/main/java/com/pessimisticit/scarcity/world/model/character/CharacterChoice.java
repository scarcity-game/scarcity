package com.pessimisticit.scarcity.world.model.character;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.pessimisticit.scarcity.world.model.Check;

/** What a user picks for a new character, by name (docs/resources.md, "Characters"). */
public record CharacterChoice(@JsonProperty(required = true) String race,
        @JsonProperty(required = true) String characterClass, @JsonProperty(required = true) String background) {

    public CharacterChoice {
        Check.text(race, "race");
        Check.text(characterClass, "characterClass");
        Check.text(background, "background");
    }
}
