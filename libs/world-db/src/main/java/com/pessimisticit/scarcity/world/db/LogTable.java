package com.pessimisticit.scarcity.world.db;

import com.pessimisticit.scarcity.world.engine.LogEntry;
import java.sql.Array;
import java.sql.PreparedStatement;
import java.sql.Timestamp;
import java.sql.Types;
import java.time.Duration;
import java.time.Instant;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.jdbc.core.JdbcTemplate;
import tools.jackson.databind.node.JsonNodeFactory;
import tools.jackson.databind.node.ObjectNode;




/** The writes to {@code area_log} and {@code area_log_head}, inside the caller's transaction. */
final class LogTable {

    private final JdbcTemplate jdbc;
    private final Duration retention;

    LogTable(JdbcTemplate jdbc, Duration retention) {
        this.jdbc = jdbc;
        this.retention = retention;
    }

    /**
     * Appends one advance's entries (or a new log's first snapshot), in seq order. Each body gets {@code advance},
     * the seq of the first of them (docs/log.md, "An entry"), so a reader can tell where one advance ends.
     */
    void append(String areaId, Instant wallTime, List<LogEntry> entries) {
        if (entries.isEmpty()) {
            return;
        }
        Timestamp ts = Timestamp.from(wallTime);
        long advance = entries.getFirst().seq();
        jdbc.batchUpdate("INSERT INTO area_log (area_id, seq, game_time, wall_time, kind, cause, root, resource, body) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?::jsonb)", entries, entries.size(), (ps, logEntry) -> {
                    ps.setString(1, areaId);
                    ps.setLong(2, logEntry.seq());
                    ps.setDouble(3, logEntry.time());
                    ps.setTimestamp(4, ts);
                    ps.setString(5, logEntry.kind().wire());
                    ps.setObject(6, logEntry.cause(), Types.BIGINT);
                    ps.setLong(7, logEntry.root());
                    ps.setString(8, logEntry.resource());
                    ps.setString(9, body(advance, logEntry).toString());
                });
    }

    private static ObjectNode body(long advance, LogEntry entry) {
        ObjectNode body = JsonNodeFactory.instance.objectNode();
        body.put("advance", advance);
        body.setAll(entry.bodyJson());
        return body;
    }

    void saveHead(String areaId, long lastSeq, Instant lastSnapshotAt) {
        jdbc.update("UPDATE area_log_head SET last_seq = ?, last_snapshot_at = ? WHERE area_id = ?", lastSeq,
                lastSnapshotAt == null ? null : Timestamp.from(lastSnapshotAt), areaId);
    }

    /** Deletes the entries before the newest snapshot that is older than the retention. */
    int prune(String areaId, Instant now) {
        Timestamp limit = Timestamp.from(now.minus(retention));
        return jdbc.update("DELETE FROM area_log WHERE area_id = ? AND seq < (SELECT max(seq) FROM area_log "
                + "WHERE area_id = ? AND kind = 'snapshot' AND wall_time < ?)", areaId, areaId, limit);
    }

    /** The root of each of {@code seqs} the log still holds; a pruned one is missing. */
    Map<Long, Long> roots(String areaId, Collection<Long> seqs) {
        Map<Long, Long> roots = new HashMap<>();
        if (seqs.isEmpty()) {
            return roots;
        }
        jdbc.query(con -> {
            PreparedStatement ps = con.prepareStatement(
                    "SELECT seq, root FROM area_log WHERE area_id = ? AND seq = ANY (?)");
            Array array = con.createArrayOf("bigint", seqs.toArray());
            ps.setString(1, areaId);
            ps.setArray(2, array);
            return ps;
        }, rs -> {
            roots.put(rs.getLong("seq"), rs.getLong("root"));
        });
        return roots;
    }
}
