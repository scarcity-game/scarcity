package com.pessimisticit.scarcity.resourcemodel;

import com.pessimisticit.scarcity.world.model.Ids;
import com.pessimisticit.scarcity.world.model.ResourceKind;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

/** The WHERE clause and bound arguments of {@link ResourceStore#find}, for the table alias {@code r}. */
record ListWhere(String sql, List<Object> args) {

    /** Filter keys are bound as parameters anyway; this keeps them sane and keeps logs readable. */
    static final Pattern FILTER_KEY = Pattern.compile("[A-Za-z0-9_.-]{1,64}");

    static ListWhere of(ResourceKind type, String gameId, String childId, Map<String, String> filter,
            List<String> has) {
        StringBuilder where = new StringBuilder(" WHERE r.type = ?");
        List<Object> args = new ArrayList<>();
        args.add(type.prefix());
        if (gameId != null) {
            where.append(" AND ").append(inGame(type));
            args.add(Ids.require("game", gameId));
        }
        if (childId != null) {
            Ids.kindOf(childId);
            where.append(" AND r.id = (SELECT p.parent_id FROM resources p WHERE p.id = ?)");
            args.add(childId);
        }
        for (Map.Entry<String, String> e : filter.entrySet()) {
            checkKey(e.getKey());
            where.append(" AND r.state ->> ? = ?");
            args.add(e.getKey());
            args.add(e.getValue());
        }
        for (String key : has) {
            checkKey(key);
            where.append(" AND r.state ->> ? IS NOT NULL");
            args.add(key);
        }
        return new ListWhere(where.toString(), args);
    }

    /** The same clause, looking parents up in {@code table} (the SQL holds no value of the request's: they are bound). */
    ListWhere readingFrom(String table) {
        return new ListWhere(sql.replace("FROM resources ", "FROM " + table + " "), args);
    }

    private static void checkKey(String key) {
        if (!FILTER_KEY.matcher(key).matches()) {
            throw new IllegalArgumentException("invalid filter key: " + key);
        }
    }

    /**
     * A predicate with one {@code ?} (the game id) for "r is in that game", by nesting parent_id lookups
     * (the {@code (parent_id, type)} index): the game itself, its areas, their entities and cells, and their items.
     */
    private static String inGame(ResourceKind type) {
        return switch (type) {
            case GAME -> "r.id = ?";
            case AREA -> "r.parent_id = ?";
            case ENTITY, CELL -> "r.parent_id IN (SELECT a.id FROM resources a WHERE a.type = 'area' AND a.parent_id = ?)";
            case ITEM -> "r.area_id IN (SELECT a.id FROM resources a WHERE a.type = 'area' AND a.parent_id = ?)";
        };
    }
}
