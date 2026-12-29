package com.pessimisticit.scarcity.world.db;

import com.pessimisticit.scarcity.world.model.WorldJson;
import com.pessimisticit.scarcity.world.model.rules.Depart;
import com.pessimisticit.scarcity.world.model.rules.LogTag;
import com.pessimisticit.scarcity.world.model.rules.MessageType;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import org.springframework.jdbc.core.JdbcTemplate;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.JsonNodeFactory;
import tools.jackson.databind.node.ObjectNode;

/**
 * The log's read query (docs/log.md, "Reading the log"). The service checks
 * the request's parameters; this reads what they ask for.
 */
public final class AreaLogReader {

    /** The most entries one read returns. */
    public static final int MAX_LIMIT = 500;

    private final JdbcTemplate jdbc;

    public AreaLogReader(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /**
     * {@code {"entries", "first", "last"}}: up to {@code limit} entries with
     * {@code seq > after} in ascending seq; {@code first}/{@code last} cover the
     * whole area log (null when it is empty), which, of an area shown as its player's character sees it, holds more
     * than the entries read: those it didn't perceive are left out. An unknown area reads as an empty log.
     *
     * @param limit 1..{@link #MAX_LIMIT}
     * @param kind null: every kind
     */
    public ObjectNode read(String areaId, long after, int limit, String kind) {
        if (limit < 1 || limit > MAX_LIMIT) {
            throw new IllegalArgumentException("limit: must be 1.." + MAX_LIMIT + ", got " + limit);
        }
        // The bounds first: an entry committed meanwhile may be read, but `last` never names one that wasn't.
        ObjectNode bounds = JsonNodeFactory.instance.objectNode();
        jdbc.query("SELECT min(seq) AS lo, max(seq) AS hi FROM area_log WHERE area_id = ?", rs -> {
            bounds.set("first", seqOrNull(rs, "lo"));
            bounds.set("last", seqOrNull(rs, "hi"));
        }, areaId);
        ObjectNode out = JsonNodeFactory.instance.objectNode();
        out.set("entries", entries(areaId, after, limit, kind));
        out.setAll(bounds);
        return out;
    }

    /**
     * The area {@code entity} left {@code areaId} for: where its departure took it, if that is the last that can be
     * read of it in that log. One that did anything there since came back.
     */
    public Optional<String> departedTo(String areaId, String entity) {
        ObjectNode named = JsonNodeFactory.instance.objectNode();
        named.putObject("loggedEffect").putObject("params").put("entity", entity);
        ObjectNode changed = JsonNodeFactory.instance.objectNode();
        changed.putArray("changes").addObject().put("id", entity);
        String shown = shownAsSeen(areaId) ? "seen" : "body";
        return jdbc.query("""
                SELECT %1$s->'loggedEffect'->>'type' AS effect, %1$s->'result'->>'toArea' AS to_area FROM area_log
                 WHERE area_id = ? AND %1$s IS NOT NULL AND (resource = ? OR %1$s @> ?::jsonb OR %1$s @> ?::jsonb)
                 ORDER BY seq DESC LIMIT 1
                """.formatted(shown),
                (rs, _) -> Depart.INSTANCE.name().equals(rs.getString("effect")) ? rs.getString("to_area") : null,
                areaId, entity, WorldJson.MODEL.toJson(named), WorldJson.MODEL.toJson(changed))
                .stream().filter(Objects::nonNull).findFirst();
    }

    private ArrayNode entries(String areaId, long after, int limit, String kind) {
        List<Object> args = new ArrayList<>(List.of(areaId, after));
        boolean seen = shownAsSeen(areaId);
        boolean wasSeen = !seen && wasShownAsSeen(areaId);
        StringBuilder sql = new StringBuilder("SELECT seq, game_time, wall_time, kind, cause, root, resource, ")
                .append(seen ? "seen AS body" : "body")
                .append(", seen IS NULL AS missed FROM area_log WHERE area_id = ? AND seq > ?");
        if (seen) {
            sql.append(" AND seen IS NOT NULL");
        }
        if (kind != null) {
            sql.append(" AND kind = ?");
            args.add(kind);
        }
        sql.append(" ORDER BY seq LIMIT ?");
        args.add(limit);
        ArrayNode entries = JsonNodeFactory.instance.arrayNode();
        jdbc.query(sql.toString(), rs -> {
            ObjectNode entry = entry(areaId, rs);
            if (wasSeen && rs.getBoolean("missed")) {
                entry.put("perceived", false);
            }
            entries.add(entry);
        }, args.toArray());
        return entries;
    }

    /** Whether the area is shown as its player's character sees it (docs/resources.md, "What a player sees"). */
    private boolean shownAsSeen(String areaId) {
        return Boolean.TRUE.equals(jdbc.queryForObject("SELECT EXISTS (SELECT 1 FROM seen_resource WHERE id = ?)",
                Boolean.class, areaId));
    }

    /** Whether it was, while that character lived. */
    private boolean wasShownAsSeen(String areaId) {
        return Boolean.TRUE.equals(jdbc.queryForObject(
                "SELECT EXISTS (SELECT 1 FROM area_log WHERE area_id = ? AND seen IS NOT NULL)", Boolean.class,
                areaId));
    }

    /** The columns, then the stored body's keys in their order (docs/log.md, "An entry"). */
    private static ObjectNode entry(String areaId, ResultSet rs) throws SQLException {
        ObjectNode node = JsonNodeFactory.instance.objectNode();
        long seq = rs.getLong("seq");
        node.put("seq", seq);
        node.put("area", areaId);
        node.put("time", rs.getDouble("game_time"));
        node.put("wallTime", rs.getTimestamp("wall_time").toInstant().toString());
        node.put("kind", rs.getString("kind"));
        node.set("cause", seqOrNull(rs, "cause"));
        node.put("root", rs.getLong("root"));
        node.put("resource", rs.getString("resource"));
        // An entry stored before entries had a tag reads as an event (docs/log.md, "Messages").
        LogTag old = MessageType.EVENT.tag();
        node.put("category", old.type().category().wireName());
        node.put("type", old.type().wireName());
        node.put("level", old.level());
        node.setAll(body(seq, rs.getString("body")));
        return node;
    }

    private static ObjectNode body(long seq, String text) {
        try {
            JsonNode body = WorldJson.MODEL.readTree(text);
            if (!body.isObject()) {
                throw new IllegalStateException("log body at seq " + seq + " is not an object");
            }
            return (ObjectNode) body;
        } catch (JacksonException e) {
            throw new IllegalStateException("unreadable log body at seq " + seq, e);
        }
    }

    private static JsonNode seqOrNull(ResultSet rs, String column) throws SQLException {
        long value = rs.getLong(column);
        return rs.wasNull() ? JsonNodeFactory.instance.nullNode() : JsonNodeFactory.instance.numberNode(value);
    }
}
