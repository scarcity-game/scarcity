package com.pessimisticit.scarcity.grazer;

import static org.assertj.core.api.Assertions.assertThat;

import com.pessimisticit.scarcity.controller.TestJwks;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Factions;
import com.pessimisticit.scarcity.world.model.Memory;
import com.pessimisticit.scarcity.world.model.Mind;
import com.pessimisticit.scarcity.world.model.Position;
import com.pessimisticit.scarcity.world.model.TurnRequest;
import com.pessimisticit.scarcity.world.model.WorldJson;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.springframework.boot.micrometer.metrics.test.autoconfigure.AutoConfigureMetrics;
import org.springframework.boot.micrometer.tracing.test.autoconfigure.AutoConfigureTracing;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalManagementPort;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import tools.jackson.databind.JsonNode;

/**
 * The wired service, as world calls it: {@code POST /turn} with a token from a test JWKS answers a
 * boar's turn with a strike at the hero who came too near and what the boar has in mind, and refuses anyone else.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "management.server.port=0",
        "controller.seed=1"})
@AutoConfigureMetrics
@AutoConfigureTracing
class GrazerAppTest {

    private static final HttpClient HTTP = HttpClient.newHttpClient();
    private static final TestJwks JWKS;

    static {
        try {
            JWKS = new TestJwks();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    @LocalServerPort
    int port;

    @LocalManagementPort
    int managementPort;

    @DynamicPropertySource
    static void props(DynamicPropertyRegistry registry) {
        registry.add("controller.jwk-set-uri", JWKS::url);
    }

    @AfterAll
    static void stop() {
        JWKS.close();
    }

    @Test
    void itAnswersABoarsTurnWithAStrikeAtTheHeroBesideItAndWhatItHasInMind() throws Exception {
        HttpResponse<String> response = post(JWKS.worldToken(), turn());

        assertThat(response.statusCode()).as(response.body()).isEqualTo(200);
        JsonNode answer = WorldJson.MODEL.readTree(response.body());
        assertThat(answer.path("actionSpec").path("type").asString()).isEqualTo("strike");
        assertThat(answer.path("actionSpec").path("params").path("target").asString()).isEqualTo(Meadow.HERO);
        assertThat(answer.path("mind").path("provoked").asDouble()).isEqualTo(3.0);
        assertThat(answer.path("mind").path("mode").asString()).isEqualTo("hunt");
        assertThat(answer.path("reported").path("choices").toString()).isEqualTo("[\"strike\",\"wait\"]");
        assertThat(get("/actuator/prometheus"))
                .contains("grazer_intents_total{application=\"grazer\",outcome=\"ok\"} 1.0");
    }

    @Test
    void itAnswersOnlyWorld() throws Exception {
        assertThat(post(null, turn()).statusCode()).isEqualTo(401);
        assertThat(post(JWKS.token("orbital", "service", Instant.now().plusSeconds(60)), turn()).statusCode())
                .isEqualTo(403);
        assertThat(post(JWKS.token("world", null, Instant.now().plusSeconds(60)), turn()).statusCode())
                .isEqualTo(403);
    }

    @Test
    void itHoldsNoSocketAndCallsNoOne() throws Exception {
        assertThat(get("/actuator/health")).doesNotContain("subscription");
    }

    private static String turn() {
        Entity boar = Meadow.creature("wild-boar", Meadow.SELF, new Position(4.0, 4.0));
        return WorldJson.MODEL.toJson(TurnRequest.builder().area(Meadow.AREA).entity(Meadow.SELF).version(1).since(3.0)
                .range(8.0)
                .self(boar)
                .memory(Memory.NONE.withMind(new Mind(Mind.Mode.HUNT, 2.0, null, null).alarmedAt(2.0)))
                .entities(List.of(Meadow.hero(new Position(4.9, 4.0))))
                .factions(Factions.standard())
                .build());
    }

    private HttpResponse<String> post(String token, String body) throws IOException, InterruptedException {
        HttpRequest.Builder builder = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + "/turn"))
                .header("Content-Type", "application/json").POST(HttpRequest.BodyPublishers.ofString(body));
        if (token != null) {
            builder.header("Authorization", "Bearer " + token);
        }
        return HTTP.send(builder.build(), HttpResponse.BodyHandlers.ofString());
    }

    private String get(String path) throws IOException, InterruptedException {
        return HTTP.send(HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + managementPort + path)).build(),
                HttpResponse.BodyHandlers.ofString()).body();
    }
}
