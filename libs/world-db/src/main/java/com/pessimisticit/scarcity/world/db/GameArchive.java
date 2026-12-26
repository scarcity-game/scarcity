package com.pessimisticit.scarcity.world.db;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * The rows behind archiving closed games (docs/games.md, "Game status"; #505): which games are due, and the
 * deletion of an archived game's areas, one area at a time. Joins the caller's transaction and starts none.
 *
 * <p>An area's rows are all those carrying its {@code area_id}: its cells, entities and their items (an entity
 * that takes the stairs is deleted from the area it leaves and created again, same id, in the one it reaches, its
 * {@code area_id} the new parent's, so no row's parent is in another area), its log,
 * its log head and its turn. The game row stays, as a tombstone.
 */
public final class GameArchive {

    private final JdbcTemplate jdbc;

    public GameArchive(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** The closed games whose status was set before {@code before}, oldest first. */
    public List<String> closedBefore(Instant before) {
        return jdbc.queryForList("""
                SELECT id FROM resources
                 WHERE type = 'game' AND state->>'status' = 'closed'
                   AND (state->>'statusAt')::timestamptz < ?
                 ORDER BY (state->>'statusAt')::timestamptz, id
                """, String.class, Timestamp.from(before));
    }

    /** Whether a user controls an entity in any of {@code gameId}'s areas: a game people played, not only services. */
    public boolean played(String gameId) {
        return Boolean.TRUE.equals(jdbc.queryForObject("""
                SELECT EXISTS (SELECT 1 FROM resources a
                                 JOIN resources e ON e.area_id = a.id AND e.type = 'entity'
                                WHERE a.parent_id = ? AND a.type = 'area'
                                  AND e.state->'controller'->>'kind' = 'user')
                """, Boolean.class, gameId));
    }

    /** The archived games that still have areas, the first closed first: a deletion to carry on. */
    public List<String> archivedWithAreas() {
        return jdbc.queryForList("""
                SELECT g.id FROM resources g
                 WHERE g.type = 'game' AND g.state->>'status' = 'archived'
                   AND EXISTS (SELECT 1 FROM resources a WHERE a.parent_id = g.id AND a.type = 'area')
                 ORDER BY (g.state->>'statusAt')::timestamptz, g.id
                """, String.class);
    }

    /** {@code gameId}'s areas, oldest first. */
    public List<String> areas(String gameId) {
        return jdbc.queryForList(
                "SELECT id FROM resources WHERE parent_id = ? AND type = 'area' ORDER BY created_at, id",
                String.class, gameId);
    }

    /**
     * Deletes {@code areaId} of {@code gameId} and every row of it, and adds one to the game's version (its child
     * list changed, as the store does for a delete); how many resources went (the area, its cells, entities, items).
     */
    public int delete(String gameId, String areaId) {
        jdbc.update("DELETE FROM turn_outbox WHERE area_id = ?", areaId);
        jdbc.update("DELETE FROM area_log WHERE area_id = ?", areaId);
        jdbc.update("DELETE FROM area_log_head WHERE area_id = ?", areaId);
        // One statement, so the parent_id foreign key is checked once all of the area is gone.
        int deleted = jdbc.update("DELETE FROM resources WHERE area_id = ?", areaId);
        jdbc.update("UPDATE resources SET version = version + 1, updated_at = clock_timestamp() WHERE id = ?", gameId);
        return deleted;
    }
}
