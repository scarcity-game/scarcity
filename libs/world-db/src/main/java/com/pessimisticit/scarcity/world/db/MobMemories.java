package com.pessimisticit.scarcity.world.db;

import com.pessimisticit.scarcity.world.model.Memory;
import com.pessimisticit.scarcity.world.model.WorldJson;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * What the mobs of intelligence services remember (docs/actions.md, "Memory"), in {@code mob_memory}, and the cells
 * each has seen, in {@code mob_seen_cell}: apart from the resources, so nothing a client can read shows it. Joins the
 * caller's transaction and starts none. The caller holds the area's lock to save.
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
            byMob.put(rs.getString(1), WorldJson.MODEL.fromJson(rs.getString(2), Memory.class));
        }, areaId);
        return new AreaMemories(byMob, this::seenBy);
    }

    private Set<String> seenBy(String mob) {
        return new HashSet<>(jdbc.queryForList("SELECT cell FROM mob_seen_cell WHERE entity = ?", String.class, mob));
    }

    /**
     * Writes the memories that changed, after the advance's entities are written: a mob it destroyed has none, and its
     * row went with it.
     */
    public void save(AreaMemories areaMemories) {
        List<Object[]> rows = areaMemories.changed().entrySet().stream()
                .map(entry -> new Object[] {WorldJson.MODEL.toJson(entry.getValue()), entry.getKey()}).toList();
        if (!rows.isEmpty()) {
            jdbc.batchUpdate("""
                    INSERT INTO mob_memory (entity, memory) SELECT id, ?::jsonb FROM resources WHERE id = ?
                    ON CONFLICT (entity) DO UPDATE SET memory = excluded.memory
                    """, rows);
        }
        saveSeen(areaMemories.newlySeen());
    }

    /** One statement for all of them: a crossing's warm-up has every mob of a new level look round. */
    private void saveSeen(Map<String, Set<String>> newlySeen) {
        List<String> mobs = new ArrayList<>();
        List<String> cells = new ArrayList<>();
        newlySeen.forEach((mob, ids) -> ids.forEach(cell -> {
            mobs.add(mob);
            cells.add(cell);
        }));
        if (!cells.isEmpty()) {
            // A cell the advance split or a mob it destroyed is gone: no row.
            jdbc.update("""
                    INSERT INTO mob_seen_cell (entity, cell)
                    SELECT m.id, c.id FROM unnest(?::text[], ?::text[]) AS seen (entity, cell)
                      JOIN resources m ON m.id = seen.entity JOIN resources c ON c.id = seen.cell
                    ON CONFLICT DO NOTHING
                    """, statement -> {
                statement.setArray(1, statement.getConnection().createArrayOf("text", mobs.toArray()));
                statement.setArray(2, statement.getConnection().createArrayOf("text", cells.toArray()));
            });
        }
    }
}
