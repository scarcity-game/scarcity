package com.pessimisticit.scarcity.auth.user;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class PasswordNormalizationTest {

    @Test
    void precomposedAndDecomposedAreEqual() {
        assertThat(new Password("é").normalized().value()).isEqualTo("é");
    }

    @Test
    void fullwidthFoldsToAscii() {
        assertThat(new Password("ｐａｓｓ").normalized().value()).isEqualTo("pass");
    }

    @Test
    void asciiIsUnchangedAndNothingElseIsTouched() {
        assertThat(new Password("  Pa ss\tWORD  ").normalized().value()).isEqualTo("  Pa ss\tWORD  ");
    }

    @Test
    void lengthIsCountedInCodePointsAfterNormalising() {
        // 7 x (e + combining acute) = 14 code points raw, 7 after NFKC: too short.
        String shortRaw = "é".repeat(7);
        assertThat(new Password(shortRaw).errors()).isEmpty();
        assertThat(new Password(shortRaw).normalized().errors()).isNotEmpty();
        assertThat(new Password("é".repeat(8)).normalized().errors()).isEmpty();
        // An emoji is one code point.
        assertThat(new Password("😀".repeat(8)).normalized().errors()).isEmpty();
        assertThat(new Password("😀".repeat(7)).normalized().errors()).isNotEmpty();
    }
}
