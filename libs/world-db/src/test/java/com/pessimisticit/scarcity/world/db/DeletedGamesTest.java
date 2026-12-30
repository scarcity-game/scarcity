package com.pessimisticit.scarcity.world.db;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.configuration.FluentConfiguration;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

/**
 * V34 and V35: the arena and orbiter games go, then the dives, with every row that hangs on them, and no row of another
 * game changes.
 */
class DeletedGamesTest extends DbTest {

    private static final String SCHEMA = "before_v34";

    private final JdbcTemplate jdbc = new JdbcTemplate(new DriverManagerDataSource(
            POSTGRES.getJdbcUrl() + "&currentSchema=" + SCHEMA, POSTGRES.getUsername(), POSTGRES.getPassword()));
    private int serial;

    private static FluentConfiguration migrations() {
        Path files = Path.of("src/main/resources/db/world").toAbsolutePath();
        return Flyway.configure().dataSource(DATA_SOURCE).locations("filesystem:" + files)
                .schemas(SCHEMA).defaultSchema(SCHEMA);
    }

    @Test
    void onlyTheDescentsAreLeft() {
        migrations().target("33").load().migrate();
        game("Descent", 2);
        game("Descent", 0);
        Map<String, List<String>> descents = rows();
        assertThat(descents).as("a row of each kind").allSatisfy((_, rows) -> assertThat(rows).isNotEmpty());
        game("Dive game", 1);
        game("Dive game", 0);
        Map<String, List<String>> withDives = rows();
        game("Arena", 1);
        game("Orbiter game", 1);
        game("Test area", 1);
        game("Arena", 0);

        migrations().target("34").load().migrate();
        assertThat(rows()).isEqualTo(withDives).isNotEqualTo(descents);

        migrations().target("35").load().migrate();
        assertThat(rows()).isEqualTo(descents);
    }

    /** Every table's rows, whatever tables there are. */
    private Map<String, List<String>> rows() {
        Map<String, List<String>> rows = new TreeMap<>();
        for (String table : jdbc.queryForList("SELECT table_name FROM information_schema.tables WHERE table_schema = ? "
                + "AND table_type = 'BASE TABLE' AND table_name <> 'flyway_schema_history'", String.class, SCHEMA)) {
            rows.put(table, jdbc.queryForList("SELECT t::text FROM " + table + " t ORDER BY 1", String.class));
        }
        return rows;
    }

    /** A game called {@code name} with a row in every table; one of no {@code areas} is archived. */
    private void game(String name, int areas) {
        String game = resource("game", null, null, "{\"name\":\"" + name + "\"}");
        jdbc.update("INSERT INTO game_totals (game_id, name, amount) VALUES (?, 'mobsKilled', 2)", game);
        jdbc.update("INSERT INTO game_events (game_id, kind, body, game_time, wall_time) "
                + "VALUES (?, 'status', '{}', 1, now())", game);
        for (int i = 0; i < areas; i++) {
            area(game);
        }
    }

    private void area(String game) {
        String area = resource("area", game, null, "{\"name\":\"" + game + "\"}");
        jdbc.update("UPDATE resources SET area_id = id WHERE id = ?", area);
        String cell = resource("cell", area, area, "{}");
        String mob = resource("entity", area, area, "{\"prototype\":\"goblin\"}");
        String item = resource("item", mob, area, "{\"prototype\":\"dagger\"}");
        jdbc.update("INSERT INTO mob_memory (entity, memory) VALUES (?, '{}')", mob);
        jdbc.update("INSERT INTO mob_seen_cell (entity, cell) VALUES (?, ?)", mob, cell);
        jdbc.update("INSERT INTO seen_resource (id, type, parent_id, area_id, version, state) "
                + "VALUES (?, 'item', ?, ?, 1, '{}')", item, mob, area);
        jdbc.update("INSERT INTO area_log (area_id, seq, game_time, wall_time, kind, root, body) "
                + "VALUES (?, 1, 0, now(), 'snapshot', 1, '{}')", area);
        jdbc.update("INSERT INTO area_log_head (area_id, last_seq) VALUES (?, 1)", area);
        jdbc.update("INSERT INTO turn_outbox (area_id, entity, since, principal) VALUES (?, ?, 0, 'brawler')", area,
                mob);
    }

    private String resource(String type, String parent, String area, String state) {
        serial++;
        String id = type + ":" + serial;
        jdbc.update("INSERT INTO resources (id, type, parent_id, area_id, version, state) "
                + "VALUES (?, ?, ?, ?, 1, ?::jsonb)", id, type, parent, area, state);
        return id;
    }
}
