package com.pessimisticit.scarcity.world.db;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * When someone last acted in a game, and the game row's locks (docs/games.md, "Game status"; #503).
 * Activity is kept per area, on its {@code area_log_head} row, which every advance already holds, so
 * the advances of one game's areas never wait for each other; a game's is the latest of its areas', or
 * when it was made. Joins the caller's transaction and starts none.
 *
 * <p>An advance takes {@link #share} on its game row and a status change {@link #lock}: an advance
 * that read the game playable commits before the game closes, and one that starts after reads it closed.
 */
public final class GameActivity {

    private final JdbcTemplate jdbc;

    public GameActivity(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** Someone acted in {@code areaId} at {@code at}. The caller holds the area's lock ({@link AreaLock#begin}). */
    public void touch(String areaId, Instant at) {
        jdbc.update("UPDATE area_log_head SET last_intent_at = ? WHERE area_id = ?", Timestamp.from(at), areaId);
    }

    /**
     * Holds {@code gameId}'s row against a status change until the transaction ends; advances don't block each other.
     */
    public void share(String gameId) {
        jdbc.query("SELECT 1 FROM resources WHERE id = ? AND type = 'game' FOR KEY SHARE", rs -> { }, gameId);
    }

    /**
     * Locks {@code gameId}'s row for a status change, waiting for the advances that hold it, and gives the game's
     * activity as it is once they committed; empty if there is no such game.
     */
    public Optional<Instant> lock(String gameId) {
        List<Integer> found = jdbc.queryForList("SELECT 1 FROM resources WHERE id = ? AND type = 'game' FOR UPDATE",
                Integer.class, gameId);
        return found.isEmpty() ? Optional.empty() : lastActive(gameId);
    }

    /** When someone last acted in {@code gameId}, or when it was made if nobody has; empty if there is no such game. */
    public Optional<Instant> lastActive(String gameId) {
        List<Timestamp> found = jdbc.queryForList("""
                SELECT greatest(g.created_at, (SELECT max(h.last_intent_at) FROM resources a
                                                  JOIN area_log_head h ON h.area_id = a.id
                                                 WHERE a.parent_id = g.id AND a.type = 'area'))
                  FROM resources g WHERE g.id = ? AND g.type = 'game'
                """, Timestamp.class, gameId);
        return found.stream().findFirst().map(Timestamp::toInstant);
    }

    /** The games that can still be played, oldest first: those a sweep looks at. */
    public List<String> playable() {
        return jdbc.queryForList("SELECT id FROM resources WHERE type = 'game' "
                + "AND coalesce(state->>'status', 'open') IN ('open', 'idle') ORDER BY created_at, id", String.class);
    }
}
