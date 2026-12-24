package com.pessimisticit.scarcity.world.games;

import com.pessimisticit.scarcity.world.model.WorldJsonException;
import com.pessimisticit.scarcity.world.model.character.CharacterChoice;
import com.pessimisticit.scarcity.world.model.character.Characters;
import java.util.List;
import org.springframework.stereotype.Component;

/** The character part of a profile's form: what a character may be made of, and the check of what a user chose. */
@Component
class CharacterForm {

    /**
     * The races, classes and backgrounds a character may be made with, by name, the one a user gets who picks none,
     * and how long a name of their own may be.
     */
    record Options(List<String> races, List<String> characterClasses, List<String> backgrounds,
            CharacterChoice defaultChoice, int maxNameLength) {
    }

    private final Characters characters;

    CharacterForm(Characters characters) {
        this.characters = characters;
    }

    Options options() {
        return new Options(characters.races(), characters.characterClasses(), characters.backgrounds(),
                characters.defaultChoice(), CharacterChoice.MAX_NAME_LENGTH);
    }

    /**
     * Checks a request's {@code options.character}; null picks the default.
     *
     * @throws WorldJsonException if it names a race, class or background there isn't
     */
    void check(CharacterChoice choice) {
        if (choice == null) {
            return;
        }
        try {
            characters.check(choice);
        } catch (IllegalArgumentException e) {
            throw new WorldJsonException("options at 'character': " + e.getMessage(), "character", e);
        }
    }
}
