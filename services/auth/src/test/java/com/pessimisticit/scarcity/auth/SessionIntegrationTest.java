package com.pessimisticit.scarcity.auth;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;
import tools.jackson.databind.ObjectMapper;

/** Sessions over HTTP (services/auth/AGENTS.md, "Sessions"). Time passes by moving the stored times back. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "auth.password.bcrypt-strength=10")
@Import(TestcontainersConfiguration.class)
class SessionIntegrationTest {

    private static final String PASSWORD = "correct horse battery";

    @LocalServerPort
    int port;

    @Autowired
    ObjectMapper json;

    @Autowired
    JdbcClient jdbc;

    private final HttpClient http = HttpClient.newHttpClient();
    private String username;
    private String user;

    @BeforeEach
    void register() throws Exception {
        username = "s_" + UUID.randomUUID().toString().substring(0, 12);
        user = json.readTree(post("register", credentials(), null).body()).get("id").asText();
    }

    @Test
    void aLoginIsRenewedAgainAndAgainByTheCookieOfTheLastAnswer() throws Exception {
        String cookie = login();
        for (int i = 0; i < 3; i++) {
            HttpResponse<String> renewed = refresh(cookie, user);
            assertThat(renewed.statusCode()).isEqualTo(200);
            assertThat(renewed.headers().firstValue("Cache-Control")).hasValue("no-store");
            String token = json.readTree(renewed.body()).get("token").asText();
            assertThat(me(token)).isEqualTo(200);
            assertThat(cookie(renewed)).isNotEqualTo(cookie);
            cookie = cookie(renewed);
        }
    }

    @Test
    void theCookieIsOutOfReachOfScriptsAndGoesOnlyToAuth() throws Exception {
        String set = post("login", credentials(), null).headers().firstValue("Set-Cookie").orElseThrow();
        assertThat(set).contains("; Path=/api/auth", "; Secure", "; HttpOnly", "; SameSite=Strict");
    }

    @Test
    void onlyTheHashIsStored() throws Exception {
        String value = login().split("=", 2)[1];
        assertThat(jdbc.sql("SELECT encode(token_hash, 'escape') FROM auth.refresh_tokens").query(String.class).list())
                .isNotEmpty().noneMatch(stored -> stored.contains(value));
    }

    @Test
    void aTokenUsedLongAgoEndsTheWholeSession() throws Exception {
        String stolen = login();
        String next = cookie(refresh(stolen, user));
        age("used_at", "2 minutes");
        assertThat(refresh(stolen, user).statusCode()).isEqualTo(401);
        assertThat(refresh(next, user).statusCode()).as("the thief's or the owner's: both are out").isEqualTo(401);
    }

    @Test
    void aTokenJustUsedStillWorksForTheOtherTab() throws Exception {
        String shared = login();
        String first = cookie(refresh(shared, user));
        String second = cookie(refresh(shared, user));
        assertThat(refresh(first, user).statusCode()).isEqualTo(200);
        assertThat(refresh(second, user).statusCode()).isEqualTo(200);
    }

    @Test
    void aSessionLeftAloneForAWeekOrAMonthOldIsOver() throws Exception {
        String idle = login();
        age("issued_at", "8 days");
        assertThat(refresh(idle, user).statusCode()).isEqualTo(401);
        String old = login();
        age("session_started_at", "31 days");
        assertThat(refresh(old, user).statusCode()).isEqualTo(401);
    }

    @Test
    void logoutEndsTheSessionAndOnlyThatOne() throws Exception {
        String here = login();
        String elsewhere = login();
        HttpResponse<String> out = post("logout", "", here);
        assertThat(out.statusCode()).isEqualTo(204);
        assertThat(out.headers().firstValue("Set-Cookie").orElseThrow()).contains("Max-Age=0");
        assertThat(refresh(here, user).statusCode()).isEqualTo(401);
        assertThat(refresh(elsewhere, user).statusCode()).isEqualTo(200);
    }

    @Test
    void anotherUsersPageGetsNothingAndSpoilsNothing() throws Exception {
        String cookie = login();
        assertThat(refresh(cookie, UUID.randomUUID().toString()).statusCode()).isEqualTo(401);
        assertThat(refresh(cookie, user).statusCode()).isEqualTo(200);
    }

    @Test
    void withoutACookieOrWithAnUnknownOneThereIsNothingToRenew() throws Exception {
        assertThat(refresh(null, user).statusCode()).isEqualTo(401);
        assertThat(refresh("scarcity_refresh=nonsense", user).statusCode()).isEqualTo(401);
        assertThat(post("logout", "", null).statusCode()).isEqualTo(204);
    }

    private void age(String column, String by) {
        jdbc.sql("UPDATE auth.refresh_tokens SET " + column + " = " + column + " - CAST(:by AS interval)"
                + " WHERE user_id = CAST(:user AS uuid)").param("by", by).param("user", user).update();
    }

    private String login() throws Exception {
        return cookie(post("login", credentials(), null));
    }

    private HttpResponse<String> refresh(String cookie, String of) throws Exception {
        return post("refresh", "{\"user\":\"" + of + "\"}", cookie);
    }

    private String credentials() {
        return "{\"username\":\"" + username + "\",\"password\":\"" + PASSWORD + "\"}";
    }

    /** The {@code name=value} a browser would send back. */
    private static String cookie(HttpResponse<String> response) {
        return response.headers().firstValue("Set-Cookie").orElseThrow().split(";", 2)[0];
    }

    private int me(String token) throws Exception {
        return http.send(HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/api/auth/me"))
                .header("Authorization", "Bearer " + token).build(), HttpResponse.BodyHandlers.ofString()).statusCode();
    }

    private HttpResponse<String> post(String path, String body, String cookie) throws Exception {
        HttpRequest.Builder request = HttpRequest.newBuilder(
                        URI.create("http://localhost:" + port + "/api/auth/" + path))
                .timeout(Duration.ofSeconds(30)).header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body));
        if (cookie != null) {
            request.header("Cookie", cookie);
        }
        return http.send(request.build(), HttpResponse.BodyHandlers.ofString());
    }
}
