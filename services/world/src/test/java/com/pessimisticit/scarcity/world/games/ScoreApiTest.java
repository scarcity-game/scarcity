package com.pessimisticit.scarcity.world.games;

import static org.assertj.core.api.Assertions.assertThat;

import com.pessimisticit.scarcity.world.TestSupport;
import com.pessimisticit.scarcity.world.WorldTest;
import com.pessimisticit.scarcity.world.model.Game;
import com.pessimisticit.scarcity.world.model.GameResult;
import java.net.http.HttpResponse;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;

/** {@code GET /api/world/scores} (docs/games.md, "High scores"; #1626). The order is libs/world-db's test. */
class ScoreApiTest extends WorldTest {

    private static final String OTHER_USER = "00000000-0000-4000-8000-0000000000bb";
    private static final Instant DIED_AT = Instant.parse("2026-12-24T18:00:00.123Z");

    private HttpResponse<String> scores(String query, String token) throws Exception {
        return get(port, "/api/world/scores" + query, token);
    }

    /** A game made as a user makes it, whose character then died {@code depth} deep. */
    private String died(String body, int depth) throws Exception {
        HttpResponse<String> made = postGame(body, TestSupport.userToken(SUB));
        assertThat(made.statusCode()).as(made.body()).isEqualTo(201);
        String game = json(made).path("game").asString();
        GameResult result = new GameResult("Alia", "human", "fighter", "adventurer", depth, 2.6123456789012345, 7, null,
                1234.56789);
        tx.executeWithoutResult(_ -> store.update(((Game) resource(game)).died(result, DIED_AT)));
        return game;
    }

    @Test
    void anyUserReadsHowEveryDescentWentToTheLastDigit() throws Exception {
        String descent = died("{\"profile\":\"descent\",\"options\":{}}", 3);
        died(ARENA, 9);
        HttpResponse<String> response = scores("", TestSupport.userToken(OTHER_USER));
        assertThat(response.statusCode()).as(response.body()).isEqualTo(200);
        assertThat(json(response)).isEqualTo(JSON.readTree("""
                {"items": [{"game": "%s", "owner": {"sub": "%s", "username": "tester"},
                            "result": {"character": "Alia", "race": "human", "characterClass": "fighter",
                                       "background": "adventurer", "depth": 3, "level": 2.6123456789012345, "kills": 7,
                                       "time": 1234.56789},
                            "won": false, "endedAt": "2026-12-24T18:00:00.123Z"}],
                 "page": 0, "size": 50, "total": 1}
                """.formatted(descent, SUB)));
    }

    @Test
    void theyComeInPages() throws Exception {
        String second = died("{\"profile\":\"descent\",\"options\":{}}", 1);
        died("{\"profile\":\"descent\",\"options\":{}}", 2);
        JsonNode page = json(scores("?page=1&size=1", TestSupport.validToken()));
        assertThat(page.path("items").findValuesAsString("game")).containsExactly(second);
        assertThat(page.path("total").asInt()).isEqualTo(2);
        for (String bad : new String[] {"?page=-1", "?size=0", "?page=first"}) {
            HttpResponse<String> response = scores(bad, TestSupport.validToken());
            assertThat(response.statusCode()).as(bad).isEqualTo(400);
            assertThat(json(response).path("error").asString()).as(bad).contains("must be");
        }
    }

    @Test
    void nobodyHasDiedYet() throws Exception {
        HttpResponse<String> response = scores("", TestSupport.validToken());
        assertThat(response.statusCode()).as(response.body()).isEqualTo(200);
        assertThat(json(response).path("items")).isEmpty();
        assertThat(json(response).path("total").asInt()).isZero();
    }

    @Test
    void itTakesAToken() throws Exception {
        assertThat(scores("", null).statusCode()).isEqualTo(401);
    }
}
