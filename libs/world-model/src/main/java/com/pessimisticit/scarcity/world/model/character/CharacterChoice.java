package com.pessimisticit.scarcity.world.model.character;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.pessimisticit.scarcity.world.model.Check;
import java.util.regex.Pattern;

/**
 * What a user picks for a new character (docs/creatures.md, "Characters"): its race, class and background, by name, and
 * optionally its own {@code name}; null: the user's username.
 */
public record CharacterChoice(@JsonProperty(required = true) String race,
        @JsonProperty(required = true) String characterClass, @JsonProperty(required = true) String background,
        @JsonInclude(JsonInclude.Include.NON_NULL) String name) {

    /** The most characters (Unicode code points) a name may have. */
    public static final int MAX_NAME_LENGTH = 32;

    /**
     * Words of letters, digits and a little punctuation, one space between them: nothing unseen or that reads as
     * markup.
     */
    private static final String WORD = "[\\p{L}\\p{M}\\p{N}'\u2019._-]+";
    private static final Pattern NAME = Pattern.compile(WORD + "(?: " + WORD + ")*");

    public CharacterChoice {
        Check.of("race").text(race);
        Check.of("characterClass").text(characterClass);
        Check.of("background").text(background);
        if (name != null) {
            checkName(name);
        }
    }

    /** A choice without a name of its own. */
    public CharacterChoice(String race, String characterClass, String background) {
        this(race, characterClass, background, null);
    }

    /** The character's name: the one chosen, else {@code username}. */
    public String nameOr(String username) {
        return name == null ? username : name;
    }

    private static void checkName(String name) {
        if (name.codePointCount(0, name.length()) > MAX_NAME_LENGTH) {
            throw new IllegalArgumentException("name: must have at most " + MAX_NAME_LENGTH + " characters");
        }
        if (!NAME.matcher(name).matches() || name.codePoints().noneMatch(Character::isLetterOrDigit)) {
            throw new IllegalArgumentException(
                    "name: may only have letters, digits, ' . _ - and single spaces between words,"
                            + " and needs a letter or digit");
        }
    }
}
