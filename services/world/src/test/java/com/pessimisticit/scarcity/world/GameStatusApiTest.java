package com.pessimisticit.scarcity.world;

import static org.assertj.core.api.Assertions.assertThat;

import com.pessimisticit.scarcity.world.model.ClosedBecause;
import com.pessimisticit.scarcity.world.model.Game;
import com.pessimisticit.scarcity.world.model.GameStatus;
import java.net.http.HttpResponse;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import tools.jackson.databind.JsonNode;

/** A game's status (docs/resources.md, "Game status"; #503): who may act in it, and the sweep. */
class GameStatusApiTest extends WorldTest {

    @Autowired GameSweep gameSweep;
    @Autowired GameSweepProperties gameSweepProperties;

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

    /** Moves the game's making and its areas' last intents {@code ago} into the past. */
    private void quietFor(Arena arena, Duration ago) {
        Timestamp then = Timestamp.from(Instant.now().minus(ago));
        jdbc.update("UPDATE resources SET created_at = ? WHERE id = ?", then, arena.game());
        jdbc.update("UPDATE area_log_head SET last_intent_at = ? WHERE area_id = ?", then, arena.area());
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
        tx.executeWithoutResult(s -> store.update(game(arena.game()).closed(ClosedBecause.ABANDONED, Instant.now())));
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
    void theSweepIdlesAQuietGameAndOpensItOnceSomeoneActs() throws Exception {
        Arena arena = arena();
        quietFor(arena, gameSweepProperties.idleAfter().plusMinutes(1));
        gameSweep.sweep();
        assertThat(game(arena.game()).status()).isEqualTo(GameStatus.IDLE);

        // Idle is still playable.
        HttpResponse<String> r = postIntent(waitIntent(arena.spectator(), 1.0), TestSupport.userToken(SUB));
        assertThat(r.statusCode()).as(r.body()).isEqualTo(200);
        gameSweep.sweep();
        assertThat(game(arena.game()).status()).isEqualTo(GameStatus.OPEN);
    }

    @Test
    void theSweepClosesAGameNobodyActedInForCloseAfterAndClearsItsTurns() throws Exception {
        Arena arena = arena();
        Arena other = arena();
        quietFor(arena, gameSweepProperties.closeAfter().plusMinutes(1));
        for (Arena a : List.of(arena, other)) {
            jdbc.update("INSERT INTO turn_outbox (area_id, entity, since, principal) VALUES (?, ?, 0, 'microbe')",
                    a.area(), a.spectator());
        }

        gameSweep.sweep();
        Game closed = game(arena.game());
        assertThat(closed.status()).isEqualTo(GameStatus.CLOSED);
        assertThat(closed.closedBecause()).isEqualTo(ClosedBecause.IDLE);
        assertThat(closed.statusAt()).isNotNull();
        assertThat(game(other.game()).status()).isEqualTo(GameStatus.OPEN);
        assertThat(jdbc.queryForList("SELECT area_id FROM turn_outbox", String.class))
                .contains(other.area()).doesNotContain(arena.area());

        // A closed game is swept no more.
        assertThat(gameSweep.sweep()).isZero();
        assertThat(game(arena.game()).version()).isEqualTo(closed.version());
    }
}
