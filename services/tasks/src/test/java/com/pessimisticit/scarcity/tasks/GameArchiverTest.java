package com.pessimisticit.scarcity.tasks;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.entry;

import com.pessimisticit.scarcity.resourcemodel.ResourceStore;
import com.pessimisticit.scarcity.world.db.GameAggregates;
import com.pessimisticit.scarcity.world.model.Area;
import com.pessimisticit.scarcity.world.model.ClosedBecause;
import com.pessimisticit.scarcity.world.model.Game;
import com.pessimisticit.scarcity.world.model.GameStatus;
import com.pessimisticit.scarcity.world.model.ResourceKind;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.support.TransactionTemplate;

/** The archiver (docs/games.md, "Game status"; #505) against Postgres ({@link TasksDbTest}). */
class GameArchiverTest extends TasksDbTest {

    private static final String SERVICE = "{\"controller\": {\"kind\": \"service\", \"principal\": \"brawler\"}}";
    private static final String USER = "{\"controller\": {\"kind\": \"user\", \"sub\": \"u-1\"}}";

    @Autowired GameArchiver gameArchiver;
    @Autowired GameArchiveProperties gameArchiveProperties;
    @Autowired ResourceStore store;
    @Autowired JdbcTemplate jdbc;
    @Autowired TransactionTemplate tx;

    private record Made(String game, List<String> areas) {
    }

    @BeforeEach
    void empty() {
        jdbc.execute(
                "TRUNCATE resources, game_totals, game_events, mob_memory, mob_seen_cell, seen_resource, "
                        + "area_log, area_log_head, turn_outbox");
    }

    /**
     * A game of two areas, each with a cell, an entity controlled as {@code controller} says, its item, a log and a
     * turn.
     */
    private Made game(String controller) {
        String game = ResourceKind.GAME.newId();
        List<String> areas = List.of(ResourceKind.AREA.newId(), ResourceKind.AREA.newId());
        tx.executeWithoutResult(_ -> {
            store.create(new Game("g").withId(game), null);
            areas.forEach(area -> store.create(new Area("room", 0.0).withId(area), game));
        });
        for (String area : areas) {
            String entity = ResourceKind.ENTITY.newId();
            row(ResourceKind.CELL.newId(), "cell", area, area, "{}");
            row(entity, "entity", area, area, controller);
            row(ResourceKind.ITEM.newId(), "item", entity, area, "{}");
            jdbc.update("INSERT INTO area_log_head (area_id, last_seq) VALUES (?, 1)", area);
            jdbc.update("""
                    INSERT INTO area_log (area_id, seq, game_time, wall_time, kind, root, body)
                    VALUES (?, 1, 0, now(), 'snapshot', 1, '{}')
                    """, area);
            jdbc.update("INSERT INTO turn_outbox (area_id, entity, since, principal) VALUES (?, ?, 0, 'brawler')",
                    area, entity);
        }
        return new Made(game, areas);
    }

    private void row(String id, String type, String parent, String area, String state) {
        jdbc.update(
                "INSERT INTO resources (id, type, parent_id, area_id, version, state) VALUES (?, ?, ?, ?, 1, ?::jsonb)",
                id, type, parent, area, state);
    }

    /** Closes the game {@code ago} in the past. */
    private void closedFor(Made made, Duration ago) {
        tx.executeWithoutResult(_ ->
                store.update(read(made.game()).closed(ClosedBecause.WON, Instant.now().minus(ago))));
    }

    private Game read(String id) {
        return (Game) store.get(id).orElseThrow();
    }

    private int rows(String table, List<String> areas) {
        return areas.stream().mapToInt(area -> jdbc.queryForObject(
                "SELECT count(*) FROM " + table + " WHERE area_id = ?", Integer.class, area)).sum();
    }

    private void assertGone(Made made) {
        for (String table : List.of("resources", "area_log", "area_log_head", "turn_outbox")) {
            assertThat(rows(table, made.areas())).as(table).isZero();
        }
        assertThat(jdbc.queryForObject("SELECT count(*) FROM resources WHERE parent_id = ?", Integer.class,
                made.game())).isZero();
    }

    @Test
    void aGameOnlyServicesPlayedIsArchivedAfterTheUnplayedGraceAndItsAreasDeleted() {
        Made unplayed = game(SERVICE);
        Made open = game(SERVICE);
        jdbc.update("INSERT INTO game_totals (game_id, name, amount) VALUES (?, 'mobsKilled', 3)", unplayed.game());
        closedFor(unplayed, gameArchiveProperties.unplayedGrace().plusMinutes(1));
        long closedVersion = read(unplayed.game()).version();

        // The game archived, and each of its two areas deleted.
        assertThat(gameArchiver.run()).isEqualTo(new Task.Outcome(3, 0));
        Game archived = read(unplayed.game());
        assertThat(archived.status()).isEqualTo(GameStatus.ARCHIVED);
        assertThat(archived.closedBecause()).isEqualTo(ClosedBecause.WON);
        // Archived, then one per area deleted.
        assertThat(archived.version()).isEqualTo(closedVersion + 3);
        assertGone(unplayed);
        // An open game is left as it was: each area, its cell, entity and item.
        assertThat(rows("resources", open.areas())).isEqualTo(8);
        assertThat(rows("area_log", open.areas())).isEqualTo(2);
        GameAggregates.Aggregates kept = new GameAggregates(jdbc).of(unplayed.game()).orElseThrow();
        assertThat(kept.totals()).as("what was counted is kept").containsExactly(entry("mobsKilled", 3.0));
        assertThat(kept.events()).extracting(event -> event.body().status()).containsExactly("archived");

        assertThat(gameArchiver.run()).isEqualTo(new Task.Outcome(0, 0));
    }

    @Test
    void aGameAUserPlayedWaitsForTheLongerGrace() {
        Made played = game(USER);
        closedFor(played, gameArchiveProperties.unplayedGrace().plusMinutes(1));
        assertThat(gameArchiver.run()).isEqualTo(new Task.Outcome(0, 0));
        assertThat(read(played.game()).status()).isEqualTo(GameStatus.CLOSED);
        assertThat(rows("resources", played.areas())).isEqualTo(8);

        empty();
        Made old = game(USER);
        closedFor(old, gameArchiveProperties.grace().plusMinutes(1));
        assertThat(gameArchiver.run().changed()).isEqualTo(3);
        assertThat(read(old.game()).status()).isEqualTo(GameStatus.ARCHIVED);
        assertGone(old);
    }

    @Test
    void anArchivedGameWithAreasLeftIsCarriedOnWith() {
        // As a run cut short by its budget leaves it: archived, its areas still there.
        Made made = game(SERVICE);
        closedFor(made, Duration.ofMinutes(1));
        tx.executeWithoutResult(_ -> store.update(read(made.game()).archived()));

        assertThat(gameArchiver.run()).isEqualTo(new Task.Outcome(2, 0));
        assertGone(made);
    }
}
