package com.pessimisticit.scarcity.world.model.character;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** The name a user may give their character. */
class CharacterChoiceTest {

    private static CharacterChoice named(String name) {
        return new CharacterChoice("human", "fighter", "adventurer", name);
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "Bob", "x", "Zo\u00eb the 3rd", "O'Brien", "Jean-Luc", "St. John", "\u6797\u51b2", "snake_case", "7"})
    void mayBeWordsInAnyScript(String name) {
        assertThat(named(name).nameOr("alice")).isEqualTo(name);
    }

    @ParameterizedTest
    @ValueSource(strings = {"", " ", " Bob", "Bob ", "Bob  Smith", "Bob\nSmith", "Bob\tSmith", "<b>Bob</b>",
        "Bob\u202eeoJ", "Bob\u200b", "...", "- -", "\ud83d\ude00"})
    void mayNotHaveStraySpacesHiddenCharactersMarkupOrNoLetters(String name) {
        assertThatThrownBy(() -> named(name)).isInstanceOf(IllegalArgumentException.class)
                .hasMessageStartingWith("name: may only");
    }

    @Test
    void hasAtMost32CharactersCountedAsAReaderWould() {
        String longest = "\ud835\udc00".repeat(CharacterChoice.MAX_NAME_LENGTH); // 32 letters outside the BMP, 64 chars
        assertThat(named(longest).name()).isEqualTo(longest);
        assertThatThrownBy(() -> named(longest + "x")).isInstanceOf(IllegalArgumentException.class)
                .hasMessage("name: must have at most 32 characters");
    }

    @Test
    void isTheUsernameWhenNoneIsChosen() {
        assertThat(new CharacterChoice("human", "fighter", "adventurer").nameOr("alice")).isEqualTo("alice");
    }
}
