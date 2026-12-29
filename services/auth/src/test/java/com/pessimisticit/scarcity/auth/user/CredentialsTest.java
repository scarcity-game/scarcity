package com.pessimisticit.scarcity.auth.user;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;

import com.pessimisticit.scarcity.auth.AuthProperties;
import com.pessimisticit.scarcity.auth.jwt.TokenService;
import com.pessimisticit.scarcity.auth.session.Sessions;
import com.pessimisticit.scarcity.auth.user.AuthExceptions.InvalidRequestException;
import java.time.Duration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class CredentialsTest {

    @ParameterizedTest
    @ValueSource(strings = {"abc", "Alice", "a_b-c", "ABC123", "___", "---",
            "abcdefghijklmnopqrstuvwxyz012345"})
    void validUsernames(String username) {
        assertThat(new Username(username).errors()).isEmpty();
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "ab", "abcdefghijklmnopqrstuvwxyz0123456", "has space", "dot.name",
            "émile", "名前です", "a@b", "tab\tx", "abc\n", "ab😀"})
    void invalidUsernames(String username) {
        assertThat(new Username(username).errors()).isNotEmpty()
                .allMatch(fieldError -> fieldError.field().equals("username"));
    }

    @Test
    void nullUsername() {
        assertThat(new Username(null).errors())
                .containsExactly(new FieldError("username", "is required"));
    }

    @Test
    void passwordLengthBoundsInCodePoints() {
        assertThat(new Password("1234567").errors()).isNotEmpty();
        assertThat(new Password("12345678").errors()).isEmpty();
        // 8 emoji = 8 code points (16 UTF-16 units, 32 UTF-8 bytes): valid.
        assertThat(new Password("😀".repeat(8)).errors()).isEmpty();
        // 7 emoji = 7 code points even though it's 14 UTF-16 units: too short.
        assertThat(new Password("😀".repeat(7)).errors()).isNotEmpty();
    }

    @Test
    void passwordByteLimit() {
        assertThat(new Password("a".repeat(72)).errors()).isEmpty();
        assertThat(new Password("a".repeat(73)).errors())
                .singleElement()
                .satisfies(fieldError -> assertThat(fieldError.message()).contains("72 bytes"));
        // 24 x 3-byte chars = 72 bytes: ok. 25 = 75 bytes: rejected although only 25 characters.
        assertThat(new Password("€".repeat(24)).errors()).isEmpty();
        assertThat(new Password("€".repeat(25)).errors()).isNotEmpty();
        // 18 x 4-byte emoji = 72 bytes ok, 19 rejected.
        assertThat(new Password("😀".repeat(18)).errors()).isEmpty();
        assertThat(new Password("😀".repeat(19)).errors()).isNotEmpty();
    }

    @Test
    void passwordOver128CharactersReportsBothLimits() {
        assertThat(new Password("a".repeat(129)).errors()).hasSize(2);
    }

    @Test
    void passwordWithUnpairedSurrogateIsRejected() {
        assertThat(new Password("abcdefgh\uD800").errors()).isNotEmpty();
    }

    @Test
    void passwordMayContainAnyOtherCharacters() {
        assertThat(new Password("pass word !\"#$%").errors()).isEmpty();
    }

    @Test
    void nullPassword() {
        assertThat(new Password(null).errors())
                .containsExactly(new FieldError("password", "is required"));
    }

    @Test
    void registrationCollectsAllErrors() {
        AuthService auth = new AuthService(mock(UserRepository.class), mock(TokenService.class),
                new AuthProperties(new AuthProperties.Jwt(null, Duration.ofHours(1)),
                        new AuthProperties.Password(10), null, null, null), new AuditLog(), mock(Sessions.class));

        assertThatThrownBy(() -> auth.register(null, null)).isInstanceOfSatisfying(InvalidRequestException.class,
                refusal -> assertThat(refusal.errors()).hasSize(2));
    }

    @Test
    void neitherSubmittedValueReachesToString() {
        assertThat(new Username("Alice_Secret").toString()).doesNotContain("Alice_Secret");
        assertThat(new Password("Pa55-Secret").toString()).doesNotContain("Pa55-Secret");
    }
}
