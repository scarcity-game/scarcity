package com.pessimisticit.scarcity.world.games;

import static org.assertj.core.api.Assertions.assertThat;

import com.pessimisticit.scarcity.world.TestRoom;
import com.pessimisticit.scarcity.world.TestSupport;
import com.pessimisticit.scarcity.world.WorldTest;
import com.pessimisticit.scarcity.world.model.ClosedBecause;
import com.pessimisticit.scarcity.world.model.Controller;
import com.pessimisticit.scarcity.world.model.Creature;
import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Game;
import com.pessimisticit.scarcity.world.model.GameResult;
import com.pessimisticit.scarcity.world.model.GameStatus;
import com.pessimisticit.scarcity.world.model.Item;
import com.pessimisticit.scarcity.world.model.ItemTemplate;
import com.pessimisticit.scarcity.world.model.Position;
import com.pessimisticit.scarcity.world.model.Prototypes;
import com.pessimisticit.scarcity.world.model.Stash;
import com.pessimisticit.scarcity.world.model.WeaponStats;
import com.pessimisticit.scarcity.world.seed.GeneratedAreas;
import java.net.URI;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;

/** A game's status (docs/games.md, "Game status"; #503): who may act in it. The sweep is services/tasks'. */
class GameStatusApiTest extends WorldTest {

    private static final String OTHER_USER = "00000000-0000-4000-8000-0000000000bb";

    private record Descent(String game, String area, String player) {
    }

    /** A descent, the same area every run, whose player is alone in it. */
    private Descent descent() throws Exception {
        chosenAreas.choose(GeneratedAreas.STRATEGIES.getFirst(), 0);
        HttpResponse<String> response = postGame(DESCENT, TestSupport.userToken(SUB));
        assertThat(response.statusCode()).as(response.body()).isEqualTo(201);
        JsonNode made = json(response);
        withoutMobs(made.path("area").asText());
        return new Descent(made.path("game").asText(), made.path("area").asText(), made.path("entity").asText());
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
        Descent descent = descent();
        JsonNode game = json(get(port, "/api/world/resources/" + descent.game(), TestSupport.validToken()));
        assertThat(game.path("status").asText()).isEqualTo("open");
        assertThat(game.has("closedBecause")).isFalse();
        JsonNode listed = json(get(port, "/api/world/resources?type=game&status=open", TestSupport.validToken()));
        assertThat(listed.path("items").findValuesAsString("id")).contains(descent.game());
    }

    @Test
    void aPlayersIntentIsWhenSomeoneLastActed() throws Exception {
        Descent descent = descent();
        assertThat(lastIntentAt(descent.area())).isNull();
        Instant before = Instant.now().minusSeconds(1);
        HttpResponse<String> response = postIntent(waitIntent(descent.player(), 1.0), TestSupport.userToken(SUB));
        assertThat(response.statusCode()).as(response.body()).isEqualTo(200);
        assertThat(lastIntentAt(descent.area())).isAfter(before);
    }

    @Test
    void aClosedGameTakesNoIntentsAndWritesNothing() throws Exception {
        Descent descent = descent();
        tx.executeWithoutResult(_ -> store.update(game(descent.game()).closed(ClosedBecause.ABANDONED, Instant.now())));
        long version = resource(descent.area()).version();

        HttpResponse<String> response = postIntent(waitIntent(descent.player(), 1.0), TestSupport.userToken(SUB));
        assertThat(response.statusCode()).as(response.body()).isEqualTo(409);
        assertThat(json(response).path("error").asText()).contains("closed");
        assertThat(resource(descent.area()).version()).isEqualTo(version);
        assertThat(lastIntentAt(descent.area())).isNull();
        // Spectating goes on.
        assertThat(get(port, "/api/world/resources/" + descent.area(), TestSupport.validToken()).statusCode())
                .isEqualTo(200);
    }

    @Test
    void anIdleGameIsStillPlayable() throws Exception {
        Descent descent = descent();
        Instant now = Instant.now();
        // The sweep (services/tasks) idles a quiet game; here it is idled by hand.
        tx.executeWithoutResult(_ -> store.update(game(descent.game())
                .swept(now.minus(Duration.ofDays(8)), now, Duration.ofDays(7), Duration.ofDays(30))));
        assertThat(game(descent.game()).status()).isEqualTo(GameStatus.IDLE);

        HttpResponse<String> response = postIntent(waitIntent(descent.player(), 1.0), TestSupport.userToken(SUB));
        assertThat(response.statusCode()).as(response.body()).isEqualTo(200);
        assertThat(lastIntentAt(descent.area())).isAfter(now.minusSeconds(1));
    }

    private HttpResponse<String> abandon(String gameId, String token) throws Exception {
        HttpRequest.Builder requestBuilder = HttpRequest
                .newBuilder(URI.create("http://127.0.0.1:" + port + "/api/world/games/" + gameId + "/abandon"))
                .POST(HttpRequest.BodyPublishers.noBody());
        if (token != null) {
            requestBuilder.header("Authorization", "Bearer " + token);
        }
        return http.send(requestBuilder.build(), HttpResponse.BodyHandlers.ofString());
    }

    @Test
    void theUserWhoMadeAGameOwnsIt() throws Exception {
        Descent descent = descent();
        JsonNode game = json(get(port, "/api/world/resources/" + descent.game(), TestSupport.validToken()));
        assertThat(game.path("owner").path("sub").asText()).isEqualTo(SUB);
        assertThat(game.path("owner").path("username").asText()).isEqualTo("tester");
        assertThat(game(descent.game()).ownedBy(SUB)).isTrue();
    }

    @Test
    void theOwnerAbandonsTheirGameAndItIsClosed() throws Exception {
        Descent descent = descent();
        jdbc.update("INSERT INTO turn_outbox (area_id, entity, since, principal) VALUES (?, ?, 0, 'microbe')",
                descent.area(), descent.player());

        HttpResponse<String> response = abandon(descent.game(), TestSupport.userToken(SUB));
        assertThat(response.statusCode()).as(response.body()).isEqualTo(200);
        JsonNode body = json(response);
        assertThat(body.path("status").asText()).isEqualTo("closed");
        assertThat(body.path("closedBecause").asText()).isEqualTo("abandoned");
        assertThat(body.path("version").asLong()).isEqualTo(game(descent.game()).version());
        assertThat(game(descent.game()).status()).isEqualTo(GameStatus.CLOSED);
        assertThat(jdbc.queryForList("SELECT area_id FROM turn_outbox", String.class)).doesNotContain(descent.area());

        HttpResponse<String> intent = postIntent(waitIntent(descent.player(), 1.0), TestSupport.userToken(SUB));
        assertThat(intent.statusCode()).as(intent.body()).isEqualTo(409);
        HttpResponse<String> again = abandon(descent.game(), TestSupport.userToken(SUB));
        assertThat(again.statusCode()).as(again.body()).isEqualTo(409);
    }

    @Test
    void onlyTheOwnerMayAbandonAGame() throws Exception {
        Descent descent = descent();
        long version = game(descent.game()).version();
        HttpResponse<String> stranger = abandon(descent.game(), TestSupport.userToken(OTHER_USER));
        assertThat(stranger.statusCode()).as(stranger.body()).isEqualTo(403);
        assertThat(json(stranger).path("error").asText()).contains("owner");
        assertThat(abandon(descent.game(), SERVICE).statusCode()).isEqualTo(403);
        assertThat(abandon(descent.game(), null).statusCode()).isEqualTo(401);
        assertThat(game(descent.game()).version()).isEqualTo(version);
        assertThat(game(descent.game()).status()).isEqualTo(GameStatus.OPEN);
        // A seeded game has no owner: nobody may abandon it.
        assertThat(abandon(TestRoom.GAME, TestSupport.userToken(SUB)).statusCode())
                .isEqualTo(403);
        assertThat(abandon("game:00000000-0000-4000-8000-0000000000ff", TestSupport.userToken(SUB)).statusCode())
                .isEqualTo(404);
    }

    @Test
    void aPlayerThatPicksThePrizeUpWinsTheGame() throws Exception {
        Descent descent = descent();
        String stash = "entity:00000000-0000-4000-8000-0000000000e2";
        String prize = "item:00000000-0000-4000-8000-0000000000e3";
        Item item = new ItemTemplate("quintessence-of-scarcity").of(444.0).withId(prize);
        tx.executeWithoutResult(_ -> {
            store.create(Stash.at(entity(descent.player()).position()).holding(Map.of(prize, item)).withId(stash),
                    descent.area());
            store.create(item, stash);
        });
        HttpResponse<String> taken = postIntent("{\"entity\":\"" + descent.player() + "\",\"actionSpec\":"
                + "{\"type\":\"pick-up\",\"params\":{\"item\":\"" + prize + "\"}}}", TestSupport.userToken(SUB));
        assertThat(taken.statusCode()).as(taken.body()).isEqualTo(200);

        Game over = game(descent.game());
        assertThat(over.status()).isEqualTo(GameStatus.CLOSED);
        assertThat(over.closedBecause()).isEqualTo(ClosedBecause.WON);
        assertThat(over.result().character()).isEqualTo("tester");
        assertThat(over.result().killedBy()).isNull();
        assertThat(over.result().time()).isEqualTo(1.0);
        HttpResponse<String> after = postIntent(waitIntent(descent.player(), 1.0), TestSupport.userToken(SUB));
        assertThat(after.statusCode()).as(after.body()).isEqualTo(409);
    }

    @Test
    void theLastCharactersDeathClosesTheGameWithHowItWent() throws Exception {
        Descent descent = descent();
        // A goblin beside the player that can't miss, played by the test's user, up first by id.
        String goblin = "entity:00000000-0000-4000-8000-0000000000e1";
        Entity player = entity(descent.player());
        Position beside = new Position(player.position().x() + 0.8, player.position().y());
        tx.executeWithoutResult(_ -> store.create(((Creature) Prototypes.standard().get("goblin").withPosition(beside)
                .withController(new Controller.User(SUB)))
                .withNaturalWeapon(new WeaponStats("unarmed", 1e6, DamageTypes.SLASHING, 1e9, 1.0, 1.0, 0.0, null))
                .withId(goblin),
                descent.area()));
        HttpResponse<String> blow = postIntent("{\"entity\":\"" + goblin + "\",\"actionSpec\":{\"type\":\"strike\","
                + "\"params\":{\"target\":\"" + descent.player() + "\"}}}", TestSupport.userToken(SUB));
        assertThat(blow.statusCode()).as(blow.body()).isEqualTo(200);

        Game over = game(descent.game());
        assertThat(over.status()).isEqualTo(GameStatus.CLOSED);
        assertThat(over.closedBecause()).isEqualTo(ClosedBecause.DIED);
        assertThat(over.result().character()).isEqualTo("tester");
        assertThat(over.result().race()).isEqualTo("human");
        assertThat(over.result().depth()).isZero();
        assertThat(over.result().killedBy()).isEqualTo(new GameResult.Killer("goblin", "goblin"));
        assertThat(store.exists(descent.player())).as("nothing is revived").isFalse();
        HttpResponse<String> after = postIntent(waitIntent(goblin, 1.0), TestSupport.userToken(SUB));
        assertThat(after.statusCode()).as(after.body()).isEqualTo(409);
        assertThat(json(after).path("error").asText()).contains("closed");
        JsonNode kept = json(get(port, "/api/world/games/" + descent.game() + "/aggregates", TestSupport.validToken()));
        assertThat(kept.path("totals").path("damageTaken").asDouble()).as("the hp it had").isEqualTo(player.hp());
        JsonNode event = kept.path("events").path(0);
        assertThat(event.path("kind").asString()).isEqualTo("status");
        assertThat(event.path("body").path("closedBecause").asString()).isEqualTo("died");
    }
}
