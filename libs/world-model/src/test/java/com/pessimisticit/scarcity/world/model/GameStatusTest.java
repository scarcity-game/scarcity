package com.pessimisticit.scarcity.world.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;

class GameStatusTest {

    private static final Instant NOW = Instant.parse("2026-11-29T12:00:00Z");
    private static final Duration IDLE_AFTER = Duration.ofDays(7);
    private static final Duration CLOSE_AFTER = Duration.ofDays(30);

    private static Game game() {
        return new Game("g").withId("game:00000000-0000-0000-0000-000000000001");
    }

    private static Game swept(Game game, Duration quiet) {
        return game.swept(NOW.minus(quiet), NOW, IDLE_AFTER, CLOSE_AFTER);
    }

    @Test
    void aNewGameIsOpenSinceItWasMade() {
        Game game = game();
        assertThat(game.status()).isEqualTo(GameStatus.OPEN);
        assertThat(game.statusAt()).isNull();
        assertThat(game.closedBecause()).isNull();
        assertThat(game.playable()).isTrue();
    }

    @Test
    void aGameWithNoStatusInItsJsonReadsAsOpen() {
        Game read = WorldJson.MODEL.fromJson(
                "{\"resourceKind\":\"game\",\"id\":\"game:00000000-0000-0000-0000-000000000001\","
                + "\"version\":1,\"name\":\"g\"}", Game.class);
        assertThat(read.status()).isEqualTo(GameStatus.OPEN);
    }

    @Test
    void theSweepLeavesARecentlyPlayedGameAlone() {
        Game game = game();
        assertThat(swept(game, Duration.ofDays(6))).isSameAs(game);
    }

    @Test
    void theSweepIdlesAQuietGameAndOpensItAgainOnceSomeoneActs() {
        Game idle = swept(game(), IDLE_AFTER);
        assertThat(idle.status()).isEqualTo(GameStatus.IDLE);
        assertThat(idle.statusAt()).isEqualTo(NOW);
        assertThat(idle.playable()).isTrue();
        assertThat(swept(idle, Duration.ofDays(8))).isSameAs(idle);

        Game open = swept(idle, Duration.ofMinutes(1));
        assertThat(open.status()).isEqualTo(GameStatus.OPEN);
        assertThat(open.closedBecause()).isNull();
    }

    @Test
    void theSweepClosesAGameQuietForCloseAfterAsIdle() {
        for (Game game : new Game[] {game(), swept(game(), IDLE_AFTER)}) {
            Game closed = swept(game, CLOSE_AFTER);
            assertThat(closed.status()).isEqualTo(GameStatus.CLOSED);
            assertThat(closed.closedBecause()).isEqualTo(ClosedBecause.IDLE);
            assertThat(closed.statusAt()).isEqualTo(NOW);
            assertThat(closed.playable()).isFalse();
        }
    }

    @Test
    void theSweepNeverTouchesAClosedGame() {
        Game closed = game().closed(ClosedBecause.WON, NOW);
        assertThat(swept(closed, Duration.ofMinutes(1))).isSameAs(closed);
        assertThat(swept(closed, Duration.ofDays(400))).isSameAs(closed);
    }

    @Test
    void aClosedGameCannotBeClosedAgain() {
        Game closed = game().closed(ClosedBecause.ABANDONED, NOW);
        assertThatThrownBy(() -> closed.closed(ClosedBecause.WON, NOW)).isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("already closed");
    }

    @Test
    void aClosedGameIsArchivedAndKeepsWhyAndWhenItWasClosed() {
        Game archived = game().closed(ClosedBecause.WON, NOW.minus(Duration.ofDays(8))).archived();
        assertThat(archived.status()).isEqualTo(GameStatus.ARCHIVED);
        assertThat(archived.closedBecause()).isEqualTo(ClosedBecause.WON);
        assertThat(archived.statusAt()).isEqualTo(NOW.minus(Duration.ofDays(8)));
        assertThat(archived.playable()).isFalse();
    }

    @Test
    void onlyAClosedGameIsArchived() {
        assertThatThrownBy(() -> game().archived()).isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("is open, not closed");
        Game archived = game().closed(ClosedBecause.WON, NOW).archived();
        assertThatThrownBy(() -> archived.archived()).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void theStatusGoesToJsonAndBack() {
        Game closed = game().closed(ClosedBecause.DIED, NOW).withVersion(2);
        JsonNode json = WorldJson.MODEL.toTree(closed);
        assertThat(json.path("status").asString()).isEqualTo("closed");
        assertThat(json.path("statusAt").asString()).isEqualTo("2026-11-29T12:00:00Z");
        assertThat(json.path("closedBecause").asString()).isEqualTo("died");
        Game read = WorldJson.MODEL.fromJson(json.toString(), Game.class);
        assertThat(read.status()).isEqualTo(GameStatus.CLOSED);
        assertThat(read.statusAt()).isEqualTo(NOW);
        assertThat(read.closedBecause()).isEqualTo(ClosedBecause.DIED);
    }

    @Test
    void closedBecauseGoesWithAClosedStatusOnly() {
        String id = "\"resourceKind\":\"game\",\"id\":\"game:00000000-0000-0000-0000-000000000001\","
                + "\"version\":1,\"name\":\"g\",";
        assertThatThrownBy(() -> WorldJson.MODEL.fromJson("{" + id + "\"status\":\"closed\"}", Game.class))
                .hasMessageContaining("closedBecause");
        assertThatThrownBy(() -> WorldJson.MODEL.fromJson("{" + id + "\"status\":\"open\",\"closedBecause\":\"won\"}",
                Game.class)).hasMessageContaining("closedBecause");
    }

    @Test
    void theOwnerIsTheUserWhoMadeTheGame() {
        Owner alice = new Owner("00000000-0000-4000-8000-0000000000aa", "alice");
        Game owned = game().withOwner(alice);
        assertThat(owned.ownedBy(alice.sub())).isTrue();
        assertThat(owned.ownedBy("someone else")).isFalse();
        assertThat(game().ownedBy(null)).isFalse();
        JsonNode json = WorldJson.MODEL.toTree(owned);
        assertThat(json.path("owner").path("sub").asString()).isEqualTo(alice.sub());
        assertThat(json.path("owner").path("username").asString()).isEqualTo("alice");
        assertThat(WorldJson.MODEL.toTree(game()).has("owner")).isFalse();
        assertThat(WorldJson.MODEL.fromJson(WorldJson.MODEL.toTree(owned.withVersion(1)), Game.class).owner())
                .isEqualTo(alice);
        assertThatThrownBy(() -> new Owner(alice.sub(), " ")).hasMessageContaining("owner.username");
    }

    @Test
    void aDeathClosesTheGameWithHowItWentAndArchivingKeepsIt() {
        GameResult result = GameResult.of(new Player("human", "alice"), null, 3, 1234.5);
        Game over = game().died(result, NOW);
        assertThat(over.status()).isEqualTo(GameStatus.CLOSED);
        assertThat(over.closedBecause()).isEqualTo(ClosedBecause.DIED);
        assertThat(over.playable()).isFalse();
        assertThat(WorldJson.MODEL.fromJson(WorldJson.MODEL.toJson(over.withVersion(1)), Game.class).result())
                .isEqualTo(result);
        assertThat(over.archived().result()).isEqualTo(result);
        assertThatThrownBy(() -> over.died(result, NOW)).isInstanceOf(IllegalStateException.class);
    }
}
