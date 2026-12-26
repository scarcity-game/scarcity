package com.pessimisticit.scarcity.resourcemodel;

import com.pessimisticit.scarcity.world.model.Ids;
import com.pessimisticit.scarcity.world.model.Resource;
import com.pessimisticit.scarcity.world.model.ResourceKind;
import com.pessimisticit.scarcity.world.model.WorldJson;
import java.sql.Array;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.SortedMap;
import java.util.TreeMap;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import tools.jackson.databind.JsonNode;

/** {@link ResourceStore} over the {@code resources} table (see resources.sql). */
public class JdbcResourceStore implements ResourceStore {

    /**
     * {@code c} is a child of {@code r}: equality, written as a range on purpose. For {@code =} the planner expects
     * the average number of children per parent, and most rows are the cells of a few areas, so it expects
     * thousands for every row and may scan the whole table once per row returned. A range between two unknowns
     * gets a fixed small share of the table whatever the statistics say, which keeps each row on the index.
     */
    private static final String IS_CHILD = "c.parent_id BETWEEN r.id AND r.id";

    private static final String SELECT_FROM = """
            SELECT r.id, r.type, r.version, r.state::text AS state,
                   (SELECT coalesce(array_agg(c.id ORDER BY c.created_at, c.id), '{}')
                      FROM %1$s c WHERE %2$s) AS children
              FROM %1$s r
            """;

    /**
     * As {@link #SELECT_FROM} for a paged listing: a game or an area (whose children have a listing of their
     * own, and number in the thousands) gets how many of each kind, the others their ids (docs/resources.md,
     * "Generic resource API"). Both read the {@code (parent_id, type, created_at, id)} index alone.
     */
    private static final String LISTED_FROM = """
            SELECT r.id, r.type, r.version, r.state::text AS state,
                   CASE WHEN r.type NOT IN ('game', 'area') THEN
                   (SELECT coalesce(array_agg(c.id ORDER BY c.created_at, c.id), '{}')
                      FROM %1$s c WHERE %2$s) END AS children,
                   CASE WHEN r.type IN ('game', 'area') THEN
                   (SELECT coalesce(jsonb_object_agg(k.type, k.n), '{}')::text
                      FROM (SELECT c.type, count(*) AS n FROM %1$s c WHERE %2$s
                             GROUP BY c.type) k) END AS child_counts
              FROM %1$s r
            """;

    private static final RowMapper<Resource> MAPPER = (rs, rowIndex) -> {
        Array childIds = rs.getArray("children");
        List<String> kids = childIds == null ? List.of() : List.of((String[]) childIds.getArray());
        return StoredState.read(rs.getString("id"), ResourceKind.of(rs.getString("type")), rs.getLong("version"),
                kids, rs.getString("state"));
    };

    private static final RowMapper<Resource> LISTED_MAPPER = (rs, rowIndex) -> {
        if (rs.getArray("children") != null) {
            return MAPPER.mapRow(rs, rowIndex);
        }
        Resource resource = StoredState.read(rs.getString("id"), ResourceKind.of(rs.getString("type")), rs.getLong("version"),
                List.of(), rs.getString("state"));
        return resource.withChildCounts(counts(rs.getString("child_counts")));
    };

    private static Map<String, Integer> counts(String json) {
        Map<String, Integer> out = new TreeMap<>();
        WorldJson.fromJson(json, JsonNode.class).properties().forEach(entry -> out.put(entry.getKey(), entry.getValue().asInt()));
        return out;
    }

    private final JdbcTemplate jdbc;
    private final String table;
    private final String select;
    private final String listed;

    public JdbcResourceStore(JdbcTemplate jdbc) {
        this(jdbc, "resources");
    }

    /**
     * A store whose reads are of {@code table}, which has the columns of {@code resources} they read: a view of it, for
     * serving something other than what is written (docs/resources.md, "What a player sees"). Its writes, and
     * {@link #areaOf} and {@link #parentOf}, which they need, are still the resources'.
     */
    public JdbcResourceStore(JdbcTemplate jdbc, String table) {
        this.jdbc = jdbc;
        this.table = table;
        this.select = SELECT_FROM.formatted(table, IS_CHILD);
        this.listed = LISTED_FROM.formatted(table, IS_CHILD);
    }

    @Override
    public Optional<Resource> get(String id) {
        return jdbc.query(select + " WHERE r.id = ?", MAPPER, id).stream().findFirst();
    }

    @Override
    public List<Resource> getAll(List<String> ids) {
        return jdbc.query(select + " WHERE r.id = ANY (?)", statement ->
                statement.setArray(1, statement.getConnection().createArrayOf("text", ids.toArray())), MAPPER);
    }

    @Override
    public boolean exists(String id) {
        return Boolean.TRUE.equals(
                jdbc.queryForObject("SELECT EXISTS (SELECT 1 FROM " + table + " WHERE id = ?)", Boolean.class, id));
    }

    @Override
    public Optional<String> areaOf(String id) {
        return jdbc.query("SELECT area_id FROM resources WHERE id = ?", (rs, rowIndex) -> rs.getString(1), id).stream()
                .filter(Objects::nonNull).findFirst();
    }

    @Override
    public Optional<String> parentOf(String id) {
        return jdbc.query("SELECT parent_id FROM resources WHERE id = ?", (rs, rowIndex) -> rs.getString(1), id).stream()
                .filter(Objects::nonNull).findFirst();
    }

    @Override
    public Page<Resource> find(ResourceQuery resourceQuery, int page, int size) {
        checkPaging(page, size);
        ListWhere where = ListWhere.of(resourceQuery.resourceKind(), resourceQuery.gameId(), resourceQuery.childId(),
                resourceQuery.filter(), resourceQuery.has()).readingFrom(table);
        return page(where.sql(), where.args(), page, size);
    }

    @Override
    public Map<String, Long> versions(String id) {
        Map<String, Long> out = new LinkedHashMap<>();
        jdbc.query("""
                WITH RECURSIVE tree(id, version, depth) AS (
                    SELECT id, version, 0 FROM %1$s WHERE id = ?
                    UNION ALL
                    SELECT r.id, r.version, t.depth + 1 FROM %1$s r JOIN tree t ON r.parent_id = t.id
                )
                SELECT id, version FROM tree ORDER BY depth, id
                """.formatted(table), rs -> {
            out.put(rs.getString(1), rs.getLong(2));
        }, id);
        return out;
    }

    @Override
    public Page<Resource> children(String parentId, ResourceKind type, int page, int size) {
        checkPaging(page, size);
        StringBuilder where = new StringBuilder(" WHERE r.parent_id = ?");
        List<Object> args = new ArrayList<>();
        args.add(parentId);
        if (type != null) {
            where.append(" AND r.type = ?");
            args.add(type.prefix());
        }
        return page(where.toString(), args, page, size);
    }

    @Override
    public SortedMap<String, List<Resource>> inArea(String areaId, ResourceKind type) {
        SortedMap<String, List<Resource>> out = new TreeMap<>();
        jdbc.query(select.replace("SELECT r.id,", "SELECT r.parent_id, r.id,")
                + " WHERE r.area_id = ? AND r.type = ? ORDER BY r.created_at, r.id", rs -> {
                    out.computeIfAbsent(rs.getString("parent_id"), parentIdKey -> new ArrayList<>()).add(MAPPER.mapRow(rs, 0));
                }, areaId, type.prefix());
        return out;
    }

    private Page<Resource> page(String where, List<Object> args, int page, int size) {
        Long total = jdbc.queryForObject("SELECT count(*) FROM " + table + " r" + where, Long.class, args.toArray());
        List<Object> pageArgs = new ArrayList<>(args);
        pageArgs.add(size);
        pageArgs.add((long) page * size);
        List<Resource> items = jdbc.query(listed + where + " ORDER BY r.created_at, r.id LIMIT ? OFFSET ?", LISTED_MAPPER,
                pageArgs.toArray());
        return new Page<>(items, page, size, total == null ? 0 : total);
    }

    private static void checkPaging(int page, int size) {
        if (page < 0) {
            throw new IllegalArgumentException("page must be >= 0");
        }
        if (size < 1 || size > MAX_SIZE) {
            throw new IllegalArgumentException("size must be 1.." + MAX_SIZE);
        }
    }

    @Override
    public WriteResult create(Resource resource, String parentId) {
        if (!matches(resource.resourceKind(), resource.id())) {
            throw new IllegalArgumentException("id " + resource.id() + " does not match type " + resource.resourceKind());
        }
        String parentArea = null;
        Long parentVersion = null;
        if (parentId != null) {
            // Bump (and row-lock) the parent first; it also yields the area to inherit.
            List<Object[]> rows = jdbc.query("""
                    UPDATE resources SET version = version + 1, updated_at = clock_timestamp()
                     WHERE id = ? RETURNING version, area_id
                    """, (rs, rowIndex) -> new Object[] {rs.getLong(1), rs.getString(2)}, parentId);
            if (rows.isEmpty()) {
                throw new ResourceNotFoundException(parentId);
            }
            parentVersion = (Long) rows.get(0)[0];
            parentArea = (String) rows.get(0)[1];
        }
        String areaId = areaIdFor(resource, parentArea);
        jdbc.update("""
                INSERT INTO resources (id, type, parent_id, area_id, version, state)
                VALUES (?, ?, ?, ?, ?, ?::jsonb)
                """, resource.id(), resource.resourceKind().prefix(), parentId, areaId, firstVersion(resource),
                new StoredState(resource).json());
        return new WriteResult(resource.id(), resource.resourceKind(), firstVersion(resource), areaId, parentId, parentVersion);
    }

    @Override
    public WriteResult update(Resource resource) {
        String id = resource.id();
        List<WriteResult> results = jdbc.query("""
                UPDATE resources SET state = ?::jsonb, version = version + 1, updated_at = clock_timestamp()
                 WHERE id = ? RETURNING type, version, area_id, parent_id
                """, (rs, rowIndex) -> new WriteResult(id, ResourceKind.of(rs.getString(1)), rs.getLong(2),
                rs.getString(3), rs.getString(4), null), new StoredState(resource).json(), id);
        if (results.isEmpty()) {
            throw new ResourceNotFoundException(id);
        }
        return results.get(0);
    }

    @Override
    public WriteResult delete(String id) {
        List<WriteResult> rows = jdbc.query("""
                SELECT type, version, area_id, parent_id FROM resources WHERE id = ? FOR UPDATE
                """, (rs, rowIndex) -> new WriteResult(id, ResourceKind.of(rs.getString(1)), rs.getLong(2),
                rs.getString(3), rs.getString(4), null), id);
        if (rows.isEmpty()) {
            throw new ResourceNotFoundException(id);
        }
        WriteResult row = rows.get(0);
        if (Boolean.TRUE.equals(jdbc.queryForObject(
                "SELECT EXISTS (SELECT 1 FROM resources WHERE parent_id = ?)", Boolean.class, id))) {
            throw new IllegalStateException("resource has children: " + id);
        }
        jdbc.update("DELETE FROM resources WHERE id = ?", id);
        Long parentVersion = null;
        if (row.parentId() != null) {
            parentVersion = jdbc.queryForObject("""
                    UPDATE resources SET version = version + 1, updated_at = clock_timestamp()
                     WHERE id = ? RETURNING version
                    """, Long.class, row.parentId());
        }
        return new WriteResult(id, row.resourceKind(), row.version(), row.areaId(), row.parentId(), parentVersion);
    }

    @Override
    public ChildrenWrite applyChildren(String parentId, List<Resource> creates, List<String> deletes,
            Resource newParent) {
        checkChildChanges(creates, deletes, newParent);
        String parentArea = lockParent(parentId);
        List<WriteResult> deleted = deleteChildren(parentId, deletes);
        List<WriteResult> created = insertChildren(parentId, parentArea, creates);
        long parentVersion = bumpParent(parentId, newParent);
        List<String> children = jdbc.queryForList(
                "SELECT id FROM resources WHERE parent_id = ? ORDER BY created_at, id", String.class, parentId);
        return new ChildrenWrite(parentId, parentVersion, children,
                created.stream().map(writeResult -> withParentVersion(writeResult, parentVersion)).toList(),
                deleted.stream().map(writeResult -> withParentVersion(writeResult, parentVersion)).toList());
    }

    /** What can be refused without reading the database. */
    private static void checkChildChanges(List<Resource> creates, List<String> deletes, Resource newParent) {
        if (creates.isEmpty() && deletes.isEmpty() && newParent == null) {
            throw new IllegalArgumentException("nothing to apply");
        }
        Set<String> seen = new HashSet<>();
        for (String id : deletes) {
            if (!seen.add(id)) {
                throw new IllegalArgumentException("id listed twice: " + id);
            }
        }
        for (Resource c : creates) {
            if (!matches(c.resourceKind(), c.id())) {
                throw new IllegalArgumentException("id " + c.id() + " does not match type " + c.resourceKind());
            }
            if (!seen.add(c.id())) {
                throw new IllegalArgumentException("id listed twice or both created and deleted: " + c.id());
            }
        }
    }

    /** Locks the parent for the rest of the transaction; this also yields its area. */
    private String lockParent(String parentId) {
        List<String> parentRows = jdbc.query("SELECT area_id FROM resources WHERE id = ? FOR UPDATE",
                (rs, rowIndex) -> rs.getString(1), parentId);
        if (parentRows.isEmpty()) {
            throw new ResourceNotFoundException(parentId);
        }
        return parentRows.get(0);
    }

    /** Locks and checks every child first, so that a refused one leaves all of them in place. */
    private List<WriteResult> deleteChildren(String parentId, List<String> deletes) {
        List<WriteResult> deleted = new ArrayList<>();
        for (String id : deletes) {
            deleted.add(lockChildless(parentId, id));
        }
        for (String id : deletes) {
            jdbc.update("DELETE FROM resources WHERE id = ?", id);
        }
        return deleted;
    }

    /** Row-locks a child of {@code parentId} that has no children of its own. */
    private WriteResult lockChildless(String parentId, String id) {
        List<WriteResult> rows = jdbc.query("""
                SELECT type, version, area_id FROM resources WHERE id = ? AND parent_id = ? FOR UPDATE
                """, (rs, rowIndex) -> new WriteResult(id, ResourceKind.of(rs.getString(1)), rs.getLong(2),
                rs.getString(3), parentId, null), id, parentId);
        if (rows.isEmpty()) {
            throw new IllegalArgumentException(id + " is not a child of " + parentId);
        }
        if (Boolean.TRUE.equals(jdbc.queryForObject(
                "SELECT EXISTS (SELECT 1 FROM resources WHERE parent_id = ?)", Boolean.class, id))) {
            throw new IllegalStateException("resource has children: " + id);
        }
        return rows.get(0);
    }

    private List<WriteResult> insertChildren(String parentId, String parentArea, List<Resource> creates) {
        List<WriteResult> created = new ArrayList<>(creates.size());
        List<Object[]> rows = new ArrayList<>(creates.size());
        for (Resource c : creates) {
            String areaId = areaIdFor(c, parentArea);
            rows.add(new Object[] {c.id(), c.resourceKind().prefix(), parentId, areaId, firstVersion(c),
                new StoredState(c).json()});
            created.add(new WriteResult(c.id(), c.resourceKind(), firstVersion(c), areaId, parentId, null));
        }
        // One JDBC batch, in order: created_at is clock_timestamp(), so the children list in the order given.
        jdbc.batchUpdate("""
                INSERT INTO resources (id, type, parent_id, area_id, version, state)
                VALUES (?, ?, ?, ?, ?, ?::jsonb)
                """, rows);
        return created;
    }

    /** Version+1, replacing the state if there is a {@code newParent}. */
    private long bumpParent(String parentId, Resource newParent) {
        return jdbc.queryForObject("""
                UPDATE resources SET version = version + 1, updated_at = clock_timestamp(),
                       state = coalesce(?::jsonb, state)
                 WHERE id = ? RETURNING version
                """, Long.class, newParent == null ? null : new StoredState(newParent).json(), parentId);
    }

    /** The {@code area_id} of a resource made under a parent in {@code parentArea}. */
    private static String areaIdFor(Resource resource, String parentArea) {
        return switch (resource.resourceKind()) {
            case AREA -> resource.id();
            case GAME -> null;
            case ENTITY, ITEM, CELL -> parentArea;
        };
    }

    /** 1, or the version a stored resource carries: an entity arriving from another area continues its sequence. */
    private static long firstVersion(Resource resource) {
        return resource.stored() ? resource.version() : 1L;
    }

    private static WriteResult withParentVersion(WriteResult writeResult, long parentVersion) {
        return new WriteResult(writeResult.id(), writeResult.resourceKind(), writeResult.version(), writeResult.areaId(), writeResult.parentId(), parentVersion);
    }

    private static boolean matches(ResourceKind kind, String id) {
        return Ids.isValid(id) && Ids.kindOf(id) == kind;
    }
}
