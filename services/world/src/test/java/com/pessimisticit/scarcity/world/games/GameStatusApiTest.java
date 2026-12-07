package com.pessimisticit.scarcity.world.games;

import static org.assertj.core.api.Assertions.assertThat;

import com.pessimisticit.scarcity.world.TestSupport;
import com.pessimisticit.scarcity.world.WorldTest;
import com.pessimisticit.scarcity.world.model.ClosedBecause;
import com.pessimisticit.scarcity.world.model.Game;
import com.pessimisticit.scarcity.world.model.GameStatus;
import com.pessimisticit.scarcity.world.seed.WorldIds;
import java.net.URI;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;

/** A game's status (docs/resources.md, "Game status"; #503): who may act in it. The sweep is services/tasks'. */
class GameStatusApiTest extends WorldTest {

    private static final String OTHER_USER = "00000000-0000-4000-8000-0000000000bb";

    private record Arena(String game, String area, String spectator) {
    }

    private Arena arena() throws Exception {
        HttpResponse<String> r = postGame(ARENA, TestSupport.userToken(SUB));
        assertThat(r.statusCode()).as(r.body()).isEqualTo(201);
        JsonNode made = json(r);
        return new Arena(made.path("game").asText(), made.path("area").asText(), made.path("entity").asText());
    }

    private Game game(String id) {
        return (Game) resource(id);
    }

    private Instant lastIntentAt(String area) {
        Timestamp at = jdbc.queryForObject("SELECT last_intent_at FROM area_log_head WHERE area_id = ?",
                Timestamp.class, area);
        return at == null ? null : at.toInstant();
    }

    @Test
    void aNewGameIsOpen() throws Exception {
        Arena arena = arena();
        JsonNode game = json(get(port, "/api/world/resources/" + arena.game(), TestSupport.validToken()));
        assertThat(game.path("status").asText()).isEqualTo("open");
        assertThat(game.has("closedBecause")).isFalse();
        JsonNode listed = json(get(port, "/api/world/resources?type=game&status=open", TestSupport.validToken()));
        assertThat(listed.path("items").findValuesAsString("id")).contains(arena.game());
    }

    @Test
    void aPlayersIntentIsWhenSomeoneLastActed() throws Exception {
        Arena arena = arena();
        assertThat(lastIntentAt(arena.area())).isNull();
        Instant before = Instant.now().minusSeconds(1);
        HttpResponse<String> r = postIntent(waitIntent(arena.spectator(), 1.0), TestSupport.userToken(SUB));
        assertThat(r.statusCode()).as(r.body()).isEqualTo(200);
        assertThat(lastIntentAt(arena.area())).isAfter(before);
    }

    @Test
    void aClosedGameTakesNoIntentsAndWritesNothing() throws Exception {
        Arena arena = arena();
        tx.executeWithoutResult(entry -> store.update(game(arena.game()).closed(ClosedBecause.ABANDONED, Instant.now())));
        long version = resource(arena.area()).version();

        HttpResponse<String> r = postIntent(waitIntent(arena.spectator(), 1.0), TestSupport.userToken(SUB));
        assertThat(r.statusCode()).as(r.body()).isEqualTo(409);
        assertThat(json(r).path("error").asText()).contains("closed");
        assertThat(resource(arena.area()).version()).isEqualTo(version);
        assertThat(lastIntentAt(arena.area())).isNull();
        // Spectating goes on.
        assertThat(get(port, "/api/world/resources/" + arena.area(), TestSupport.validToken()).statusCode())
                .isEqualTo(200);
    }

    @Test
    void anIdleGameIsStillPlayable() throws Exception {
        Arena arena = arena();
        Instant now = Instant.now();
        // The sweep (services/tasks) idles a quiet game; here it is idled by hand.
        tx.executeWithoutResult(entry -> store.update(game(arena.game())
                .swept(now.minus(Duration.ofDays(8)), now, Duration.ofDays(7), Duration.ofDays(30))));
        assertThat(game(arena.game()).status()).isEqualTo(GameStatus.IDLE);

        HttpResponse<String> r = postIntent(waitIntent(arena.spectator(), 1.0), TestSupport.userToken(SUB));
        assertThat(r.statusCode()).as(r.body()).isEqualTo(200);
        assertThat(lastIntentAt(arena.area())).isAfter(now.minusSeconds(1));
    }

    private HttpResponse<String> abandon(String gameId, String token) throws Exception {
        HttpRequest.Builder b = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + "/api/world/games/"
                + gameId + "/abandon")).POST(HttpRequest.BodyPublishers.noBody());
        if (token != null) {
            b.header("Authorization", "Bearer " + token);
        }
        return http.send(b.build(), HttpResponse.BodyHandlers.ofString());
    }

    @Test
    void theUserWhoMadeAGameOwnsIt() throws Exception {
        Arena arena = arena();
        JsonNode game = json(get(port, "/api/world/resources/" + arena.game(), TestSupport.validToken()));
        assertThat(game.path("owner").path("sub").asText()).isEqualTo(SUB);
        assertThat(game.path("owner").path("username").asText()).isEqualTo("tester");
        assertThat(game(arena.game()).ownedBy(SUB)).isTrue();
    }

    @Test
    void theOwnerAbandonsTheirGameAndItIsClosed() throws Exception {
        Arena arena = arena();
        jdbc.update("INSERT INTO turn_outbox (area_id, entity, since, principal) VALUES (?, ?, 0, 'microbe')",
                arena.area(), arena.spectator());

        HttpResponse<String> r = abandon(arena.game(), TestSupport.userToken(SUB));
        assertThat(r.statusCode()).as(r.body()).isEqualTo(200);
        JsonNode body = json(r);
        assertThat(body.path("status").asText()).isEqualTo("closed");
        assertThat(body.path("closedBecause").asText()).isEqualTo("abandoned");
        assertThat(body.path("version").asLong()).isEqualTo(game(arena.game()).version());
        assertThat(game(arena.game()).status()).isEqualTo(GameStatus.CLOSED);
        assertThat(jdbc.queryForList("SELECT area_id FROM turn_outbox", String.class)).doesNotContain(arena.area());

        HttpResponse<String> intent = postIntent(waitIntent(arena.spectator(), 1.0), TestSupport.userToken(SUB));
        assertThat(intent.statusCode()).as(intent.body()).isEqualTo(409);
        HttpResponse<String> again = abandon(arena.game(), TestSupport.userToken(SUB));
        assertThat(again.statusCode()).as(again.body()).isEqualTo(409);
    }

    @Test
    void onlyTheOwnerMayAbandonAGame() throws Exception {
        Arena arena = arena();
        long version = game(arena.game()).version();
        HttpResponse<String> stranger = abandon(arena.game(), TestSupport.userToken(OTHER_USER));
        assertThat(stranger.statusCode()).as(stranger.body()).isEqualTo(403);
        assertThat(json(stranger).path("error").asText()).contains("owner");
        assertThat(abandon(arena.game(), ORBITAL).statusCode()).isEqualTo(403);
        assertThat(abandon(arena.game(), null).statusCode()).isEqualTo(401);
        assertThat(game(arena.game()).version()).isEqualTo(version);
        assertThat(game(arena.game()).status()).isEqualTo(GameStatus.OPEN);
        // A seeded game has no owner: nobody may abandon it.
        assertThat(abandon(WorldIds.GAME, TestSupport.userToken(SUB)).statusCode())
                .isEqualTo(403);
        assertThat(abandon("game:00000000-0000-4000-8000-0000000000ff", TestSupport.userToken(SUB)).statusCode())
                .isEqualTo(404);
    }
}
