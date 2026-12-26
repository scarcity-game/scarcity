package com.pessimisticit.scarcity.world.db;

import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * How far a game has got, over all its areas: whether a player's character is still in it, and how deep it goes
 * (docs/games.md, "Game status"; #1508). Joins the caller's transaction and starts none.
 */
public final class GameProgress {

    private final JdbcTemplate jdbc;

    public GameProgress(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** Whether a player's character is in {@code gameId}, or on its way between two of its areas. */
    public boolean hasPlayer(String gameId) {
        List<Integer> found = jdbc.queryForList("""
                SELECT 1 FROM resources a JOIN resources e ON e.parent_id = a.id
                 WHERE a.parent_id = ? AND a.type = 'area' AND e.type = 'entity'
                   AND 'player' IN (e.state->>'entityKind', e.state->'entity'->>'entityKind')
                 LIMIT 1
                """, Integer.class, gameId);
        return !found.isEmpty();
    }

    /**
     * The {@code depth} of the deepest area made in {@code gameId}; 0 when it has none. An area is made when someone
     * enters it.
     */
    public int deepest(String gameId) {
        Integer depth = jdbc.queryForObject("""
                SELECT coalesce(max((state->>'depth')::int), 0) FROM resources WHERE parent_id = ? AND type = 'area'
                """, Integer.class, gameId);
        return depth == null ? 0 : depth;
    }
}
