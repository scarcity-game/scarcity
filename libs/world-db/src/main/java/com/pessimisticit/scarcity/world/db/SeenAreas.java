package com.pessimisticit.scarcity.world.db;

import com.pessimisticit.scarcity.resourcemodel.ChangeBatch.Change;
import com.pessimisticit.scarcity.resourcemodel.StoredState;
import com.pessimisticit.scarcity.world.engine.Seen;
import com.pessimisticit.scarcity.world.engine.SeenArea;
import com.pessimisticit.scarcity.world.model.Area;
import com.pessimisticit.scarcity.world.model.Resource;
import com.pessimisticit.scarcity.world.model.ResourceKind;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * The views of the areas that are shown as their player's character sees them (docs/resources.md, "What a player
 * sees"), in {@code seen_resource}. Joins the caller's transaction and starts none; the caller holds the area's lock.
 */
public final class SeenAreas {

    private final JdbcTemplate jdbc;

    public SeenAreas(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** What has been seen of {@code areaId}; empty when it is shown whole. */
    Optional<SeenArea> load(String areaId) {
        Map<String, Seen> things = new LinkedHashMap<>();
        List<Area> area = new ArrayList<>();
        jdbc.query("""
                SELECT id, type, parent_id, version, state::text AS state FROM seen_resource
                 WHERE area_id = ? ORDER BY created_at, id
                """, row -> {
            Resource resource = resource(row);
            if (resource instanceof Area told) {
                area.add(told);
            } else {
                things.put(resource.id(), new Seen(resource, row.getString("parent_id")));
            }
        }, areaId);
        return area.stream().findFirst().map(told -> new SeenArea(told, things));
    }

    private static Resource resource(ResultSet row) throws SQLException {
        return StoredState.read(row.getString("id"), ResourceKind.of(row.getString("type")), row.getLong("version"),
                List.of(), row.getString("state")).withChildren(null);
    }

    /**
     * Whether {@code id}, in {@code areaId}, is out of the player's sight: the area is a view, and it isn't in it, or
     * only remembered.
     */
    public boolean hides(String areaId, String id) {
        return Boolean.TRUE.equals(jdbc.queryForObject("""
                SELECT EXISTS (SELECT 1 FROM seen_resource WHERE id = ?)
                   AND NOT EXISTS (\
                SELECT 1 FROM seen_resource WHERE id = ? AND area_id = ? AND NOT state ?? 'remembered')
                """, Boolean.class, areaId, id, areaId));
    }

    /**
     * The area clients are shown {@code entity} in now; empty when they are shown it in none, or only as it is
     * remembered.
     */
    public Optional<String> areaShowing(String entity) {
        return jdbc.queryForList("""
                SELECT area_id FROM shown_resource WHERE id = ? AND type = 'entity' AND NOT state ?? 'remembered'
                """, String.class, entity).stream().findFirst();
    }

    /** Stores the first view of an area. */
    void begin(SeenArea seen) {
        String areaId = seen.area().id();
        jdbc.update("""
                INSERT INTO seen_resource (id, type, parent_id, area_id, version, state)
                SELECT id, type, parent_id, id, ?, ?::jsonb FROM resources WHERE id = ?
                """, seen.area().version(), new StoredState(seen.area()).json(), areaId);
        write(areaId, seen.things().values().stream());
    }

    /** Stores {@code after}, which follows {@code before}; the changes that take a client from one to the other. */
    List<Change> save(SeenArea before, SeenArea after) {
        String areaId = after.area().id();
        jdbc.update("UPDATE seen_resource SET version = ?, state = ?::jsonb WHERE id = ?", after.area().version(),
                new StoredState(after.area()).json(), areaId);
        List<Object[]> gone = before.things().keySet().stream().filter(id -> !after.things().containsKey(id))
                .map(id -> new Object[] {id}).toList();
        jdbc.batchUpdate("DELETE FROM seen_resource WHERE id = ?", gone);
        write(areaId, after.things().entrySet().stream()
                .filter(entry -> changed(before.things().get(entry.getKey()), entry.getValue()))
                .map(Map.Entry::getValue));
        return changes(before, after);
    }

    private static boolean changed(Seen old, Seen now) {
        return old == null || old.resource().version() != now.resource().version();
    }

    /** One that was in another area's view is only in this one now: it was seen here. */
    private void write(String areaId, Stream<Seen> things) {
        List<Object[]> rows = things
                .map(seen -> new Object[] {seen.resource().id(), seen.resource().resourceKind().prefix(),
                        seen.parent(), areaId, seen.resource().version(), new StoredState(seen.resource()).json()})
                .toList();
        jdbc.batchUpdate("""
                INSERT INTO seen_resource (id, type, parent_id, area_id, version, state) \
                VALUES (?, ?, ?, ?, ?, ?::jsonb)
                ON CONFLICT (id) DO UPDATE SET parent_id = excluded.parent_id, area_id = excluded.area_id,
                       version = excluded.version, state = excluded.state
                """, rows);
    }

    /** The area's update first, then what changed or came into view, then what went. */
    private static List<Change> changes(SeenArea before, SeenArea after) {
        Map<String, List<String>> added = new HashMap<>();
        Map<String, List<String>> removed = new HashMap<>();
        after.things().forEach((id, seen) -> {
            if (!before.things().containsKey(id)) {
                added.computeIfAbsent(seen.parent(), _ -> new ArrayList<>()).add(id);
            }
        });
        before.things().forEach((id, seen) -> {
            if (!after.things().containsKey(id)) {
                removed.computeIfAbsent(seen.parent(), _ -> new ArrayList<>()).add(id);
            }
        });
        String areaId = after.area().id();
        List<Change> changes = new ArrayList<>();
        changes.add(Change.update(before.area(), after.area(), added.get(areaId), removed.get(areaId)));
        after.things().forEach((id, seen) -> {
            Seen old = before.things().get(id);
            if (old == null) {
                changes.add(Change.created(id, seen.resource().resourceKind(), seen.resource().version()));
            } else if (changed(old, seen)) {
                changes.add(Change.update(old.resource(), seen.resource(), added.get(id), removed.get(id)));
            }
        });
        before.things().forEach((id, seen) -> {
            if (!after.things().containsKey(id)) {
                changes.add(Change.deleted(id, seen.resource().resourceKind()));
            }
        });
        return changes;
    }

    /** Shows every area of {@code gameId} whole again; the areas it was not so for. */
    List<String> lift(String gameId) {
        List<String> areas = jdbc.queryForList(
                "SELECT id FROM seen_resource WHERE type = 'area' AND parent_id = ? ORDER BY id",
                String.class, gameId);
        areas.forEach(area -> jdbc.update("DELETE FROM seen_resource WHERE area_id = ?", area));
        return areas;
    }
}
