package com.pessimisticit.scarcity.world.db;

import com.pessimisticit.scarcity.world.model.Memory;
import com.pessimisticit.scarcity.world.model.WorldJson;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * What the mobs of intelligence services remember (docs/actions.md, "Memory"), in {@code mob_memory}, and, for one
 * away from the level it was made in ({@code mob_home}), the cells it has seen, in {@code mob_seen_cell}: apart from
 * the resources, so nothing a client can read shows it. Joins the caller's transaction and starts none. The caller holds
 * the area's lock to save.
 */
public final class MobMemories {

    private final JdbcTemplate jdbc;

    public MobMemories(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** The memories of the mobs in {@code areaId}. */
    public AreaMemories load(String areaId) {
        Map<String, Memory> byMob = new HashMap<>();
        jdbc.query("""
                SELECT m.entity, m.memory::text FROM mob_memory m JOIN resources r ON r.id = m.entity
                 WHERE r.area_id = ?
                """, rs -> {
            byMob.put(rs.getString(1), WorldJson.fromJson(rs.getString(2), Memory.class));
        }, areaId);
        return new AreaMemories(byMob, seenByVisitors(areaId));
    }

    /**
     * The cells seen in {@code areaId} by each mob of its game whose home is another level. A mob that is on its way
     * here is among them: it may arrive, and have its first turn, in the advance that is about to run.
     */
    private Map<String, Set<String>> seenByVisitors(String areaId) {
        Map<String, Set<String>> seen = new HashMap<>();
        jdbc.query("""
                SELECT h.entity, c.id FROM mob_home h
                  JOIN resources a ON a.parent_id = h.game AND a.id = ?
                  LEFT JOIN mob_seen_cell s ON s.entity = h.entity
                  LEFT JOIN resources c ON c.id = s.cell AND c.area_id = a.id
                 WHERE h.home <> a.id
                """, rs -> {
            Set<String> cells = seen.computeIfAbsent(rs.getString(1), _ -> new HashSet<>());
            if (rs.getString(2) != null) {
                cells.add(rs.getString(2));
            }
        }, areaId);
        return seen;
    }

    /**
     * {@code mob} takes the stairs from {@code areaId}. The first time, that is where it was made, so its home from now
     * on, which it knows whenever it is back.
     */
    public void left(String mob, String areaId) {
        jdbc.update("""
                INSERT INTO mob_home (entity, game, home) SELECT ?, parent_id, id FROM resources WHERE id = ?
                ON CONFLICT (entity) DO NOTHING
                """, mob, areaId);
    }

    /**
     * Writes the memories that changed, after the advance's entities are written: a mob it destroyed has none, and its
     * row went with it.
     */
    public void save(AreaMemories areaMemories) {
        List<Object[]> rows = areaMemories.changed().entrySet().stream()
                .map(entry -> new Object[] {WorldJson.toJson(entry.getValue()), entry.getKey()}).toList();
        if (!rows.isEmpty()) {
            jdbc.batchUpdate("""
                    INSERT INTO mob_memory (entity, memory) SELECT id, ?::jsonb FROM resources WHERE id = ?
                    ON CONFLICT (entity) DO UPDATE SET memory = excluded.memory
                    """, rows);
        }
        List<Object[]> cells = areaMemories.newlySeen().entrySet().stream()
                .flatMap(entry -> entry.getValue().stream().map(cell -> new Object[] {cell, entry.getKey()})).toList();
        if (!cells.isEmpty()) {
            // A cell the advance split or a mob it destroyed is gone: no row.
            jdbc.batchUpdate("""
                    INSERT INTO mob_seen_cell (entity, cell) SELECT m.id, c.id FROM resources m, resources c
                     WHERE c.id = ? AND m.id = ? ON CONFLICT DO NOTHING
                    """, cells);
        }
    }
}
