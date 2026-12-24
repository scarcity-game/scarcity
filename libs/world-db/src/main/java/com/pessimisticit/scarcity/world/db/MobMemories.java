package com.pessimisticit.scarcity.world.db;

import com.pessimisticit.scarcity.world.model.Memory;
import com.pessimisticit.scarcity.world.model.WorldJson;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * What the mobs of intelligence services remember (docs/actions.md, "Memory"), in {@code mob_memory}: apart from the
 * resources, so nothing a client can read shows it. Joins the caller's transaction and starts none. The caller holds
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
        return new AreaMemories(byMob);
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
    }
}
