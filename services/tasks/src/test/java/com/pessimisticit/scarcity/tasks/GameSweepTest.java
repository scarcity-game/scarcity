package com.pessimisticit.scarcity.tasks;

import static org.assertj.core.api.Assertions.assertThat;

import com.pessimisticit.scarcity.resourcemodel.ResourceStore;
import com.pessimisticit.scarcity.world.model.Area;
import com.pessimisticit.scarcity.world.model.ClosedBecause;
import com.pessimisticit.scarcity.world.model.Game;
import com.pessimisticit.scarcity.world.model.GameStatus;
import com.pessimisticit.scarcity.world.model.Ids;
import com.pessimisticit.scarcity.world.model.ResourceKind;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

/**
 * The game sweep (docs/resources.md, "Game status"; #503, #578) against Postgres (prod's version) with the world
 * schema made from libs/world-db's migrations, as world makes it. The context's own run sweeps the empty schema.
 */
@SpringBootTest
class GameSweepTest {

    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer(DockerImageName.parse("postgres:18.6"));

    static {
        POSTGRES.start();
        Flyway.configure().dataSource(POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword())
                .locations("classpath:db/world").schemas("world").defaultSchema("world").createSchemas(true)
                .load().migrate();
    }

    @DynamicPropertySource
    static void props(DynamicPropertyRegistry r) {
        r.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        r.add("spring.datasource.username", POSTGRES::getUsername);
        r.add("spring.datasource.password", POSTGRES::getPassword);
    }

    @Autowired GameSweep gameSweep;
    @Autowired GameSweepProperties gameSweepProperties;
    @Autowired TaskRun taskRun;
    @Autowired ResourceStore store;
    @Autowired JdbcTemplate jdbc;
    @Autowired TransactionTemplate tx;

    private record Made(String game, String area) {
    }

    @BeforeEach
    void empty() {
        jdbc.execute("TRUNCATE resources, area_log_head, turn_outbox");
    }

    /** A game with one area, nobody having acted in it, and a turn of the area's in the outbox. */
    private Made game() {
        String game = Ids.newId(ResourceKind.GAME);
        String area = Ids.newId(ResourceKind.AREA);
        tx.executeWithoutResult(s -> {
            store.create(new Game("g").withId(game), null);
            store.create(new Area("room", 0.0).withId(area), game);
        });
        jdbc.update("INSERT INTO area_log_head (area_id, last_seq) VALUES (?, 0)", area);
        jdbc.update("INSERT INTO turn_outbox (area_id, entity, since, principal) VALUES (?, 'entity:x', 0, 'microbe')",
                area);
        return new Made(game, area);
    }

    /** Moves the game's making and its area's last intent {@code ago} into the past. */
    private void quietFor(Made made, Duration ago) {
        Timestamp then = Timestamp.from(Instant.now().minus(ago));
        jdbc.update("UPDATE resources SET created_at = ? WHERE id = ?", then, made.game());
        jdbc.update("UPDATE area_log_head SET last_intent_at = ? WHERE area_id = ?", then, made.area());
    }

    private Game read(String id) {
        return (Game) store.get(id).orElseThrow();
    }

    @Test
    void aQuietGameIsIdledAndOpenedAgainOnceSomeoneActs() {
        Made made = game();
        quietFor(made, gameSweepProperties.idleAfter().plusMinutes(1));
        assertThat(gameSweep.run()).isEqualTo(new Task.Outcome(1, 0));
        assertThat(read(made.game()).status()).isEqualTo(GameStatus.IDLE);
        // Idle is playable: its turns stay.
        assertThat(jdbc.queryForList("SELECT area_id FROM turn_outbox", String.class)).contains(made.area());

        jdbc.update("UPDATE area_log_head SET last_intent_at = now() WHERE area_id = ?", made.area());
        assertThat(gameSweep.run().changed()).isOne();
        assertThat(read(made.game()).status()).isEqualTo(GameStatus.OPEN);
    }

    @Test
    void aGameNobodyActedInForCloseAfterIsClosedAndItsTurnsCleared() {
        Made quiet = game();
        Made busy = game();
        quietFor(quiet, gameSweepProperties.closeAfter().plusMinutes(1));

        assertThat(gameSweep.run()).isEqualTo(new Task.Outcome(1, 0));
        Game closed = read(quiet.game());
        assertThat(closed.status()).isEqualTo(GameStatus.CLOSED);
        assertThat(closed.closedBecause()).isEqualTo(ClosedBecause.IDLE);
        assertThat(closed.statusAt()).isNotNull();
        assertThat(read(busy.game()).status()).isEqualTo(GameStatus.OPEN);
        assertThat(jdbc.queryForList("SELECT area_id FROM turn_outbox", String.class))
                .contains(busy.area()).doesNotContain(quiet.area());

        // A closed game is swept no more.
        assertThat(gameSweep.run().changed()).isZero();
        assertThat(read(quiet.game()).version()).isEqualTo(closed.version());
    }

    @Test
    void anAbandonedGameIsLeftAlone() {
        Made made = game();
        tx.executeWithoutResult(s -> store.update(read(made.game()).closed(ClosedBecause.ABANDONED, Instant.now())));
        quietFor(made, gameSweepProperties.closeAfter().plusMinutes(1));
        assertThat(gameSweep.run()).isEqualTo(new Task.Outcome(0, 0));
        assertThat(read(made.game()).closedBecause()).isEqualTo(ClosedBecause.ABANDONED);
    }

    @Test
    void aRunThatChangedNothingExitsZero() {
        taskRun.run(null);
        assertThat(taskRun.getExitCode()).isZero();
    }
}
