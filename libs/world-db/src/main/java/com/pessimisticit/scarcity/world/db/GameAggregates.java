package com.pessimisticit.scarcity.world.db;

import com.pessimisticit.scarcity.world.model.WorldJson;
import java.sql.Timestamp;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.SortedMap;
import java.util.TreeMap;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * What is kept of a game when its areas and their log are gone (docs/games.md, "Totals and notable events"; #506): its
 * totals and its notable events. Joins the caller's transaction and starts none.
 */
public final class GameAggregates {

    private final JdbcTemplate jdbc;

    public GameAggregates(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** One game's, the events oldest first. */
    public record Aggregates(String game, Map<String, Double> totals, List<GameEvent> events) {
    }

    /** One game's totals, by name. */
    public record Totals(String game, Map<String, Double> totals) {
    }

    /** Adds {@code totals} to those of the game {@code areaId} is in; nothing for an area in none. */
    void add(String areaId, SortedMap<String, Double> totals) {
        totals.forEach((name, amount) -> jdbc.update("""
                INSERT INTO game_totals (game_id, name, amount)
                SELECT parent_id, ?, ? FROM resources WHERE id = ? AND parent_id IS NOT NULL
                ON CONFLICT (game_id, name) DO UPDATE SET amount = game_totals.amount + excluded.amount
                """, name, amount, areaId));
    }

    public void record(String gameId, GameEvent event) {
        jdbc.update("INSERT INTO game_events (game_id, kind, body, game_time, wall_time) VALUES (?, ?, ?::jsonb, ?, ?)",
                gameId, event.kind(), WorldJson.MODEL.toJson(event.body()), event.time(),
                Timestamp.from(event.wallTime()));
    }

    /** The game time in {@code gameId}: that of the area furthest on; 0 when it has none. */
    double time(String gameId) {
        Double time = jdbc.queryForObject("""
                SELECT coalesce(max((state->>'time')::float8), 0) FROM resources WHERE parent_id = ? AND type = 'area'
                """, Double.class, gameId);
        return time == null ? 0.0 : time;
    }

    /** Those of {@code gameId}; empty if there is no such game. */
    public Optional<Aggregates> of(String gameId) {
        if (jdbc.queryForList("SELECT 1 FROM resources WHERE id = ? AND type = 'game'", gameId).isEmpty()) {
            return Optional.empty();
        }
        SortedMap<String, Double> totals = new TreeMap<>();
        jdbc.query("SELECT name, amount FROM game_totals WHERE game_id = ?",
                rs -> { totals.put(rs.getString("name"), rs.getDouble("amount")); }, gameId);
        List<GameEvent> events = jdbc.query(
                "SELECT kind, body, game_time, wall_time FROM game_events WHERE game_id = ? ORDER BY id",
                (rs, _) -> new GameEvent(rs.getString("kind"),
                        WorldJson.MODEL.fromJson(rs.getString("body"), GameEvent.Body.class),
                        rs.getDouble("game_time"), rs.getTimestamp("wall_time").toInstant()), gameId);
        return Optional.of(new Aggregates(gameId, totals, events));
    }

    /** The totals of each of {@code gameIds} that has any, by id. */
    public List<Totals> totals(List<String> gameIds) {
        Map<String, Map<String, Double>> games = new LinkedHashMap<>();
        jdbc.query("SELECT game_id, name, amount FROM game_totals WHERE game_id = ANY (?) ORDER BY game_id, name",
                rs -> {
                    games.computeIfAbsent(rs.getString("game_id"), _ -> new LinkedHashMap<>())
                            .put(rs.getString("name"), rs.getDouble("amount"));
                }, (Object) gameIds.toArray(String[]::new));
        return games.entrySet().stream().map(game -> new Totals(game.getKey(), game.getValue())).toList();
    }
}
