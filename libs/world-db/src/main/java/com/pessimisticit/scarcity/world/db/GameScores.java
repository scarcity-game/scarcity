package com.pessimisticit.scarcity.world.db;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.pessimisticit.scarcity.resourcemodel.Page;
import com.pessimisticit.scarcity.world.model.GameResult;
import com.pessimisticit.scarcity.world.model.Owner;
import com.pessimisticit.scarcity.world.model.WorldJson;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * The high scores (docs/games.md, "High scores"; #1626): the descents their character's death ended, archived ones
 * too, the best first. Only such a game has a {@code result}, and the server names every descent, and nothing else,
 * "Descent" (libs/world-seed, {@code DescentGame}).
 */
public final class GameScores {

    private static final String DESCENTS_THAT_ENDED = """
             FROM resources
            WHERE type = 'game' AND state->>'name' = 'Descent' AND state->'result' IS NOT NULL
            """;

    private final JdbcTemplate jdbc;

    public GameScores(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /**
     * How one descent went.
     *
     * @param owner who made it, and played it; null when nobody did
     * @param diedAt the wall time of the death
     */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record Score(String game, Owner owner, GameResult result, Instant diedAt) {
    }

    /**
     * One page of them: the deepest first, then the higher level, the more kills and the shorter time, then the one
     * made first.
     *
     * @param page from 0
     */
    public Page<Score> best(int page, int size) {
        Long total = jdbc.queryForObject("SELECT count(*)" + DESCENTS_THAT_ENDED, Long.class);
        List<Score> scores = jdbc.query("SELECT id, state->>'owner' AS owner, state->>'result' AS result, "
                + "state->>'statusAt' AS died_at" + DESCENTS_THAT_ENDED + """
                ORDER BY (state->'result'->>'depth')::int DESC, (state->'result'->>'level')::float8 DESC,
                         (state->'result'->>'kills')::int DESC, (state->'result'->>'time')::float8, created_at, id
                LIMIT ? OFFSET ?
                """, (rs, rowIndex) -> score(rs), size, (long) page * size);
        return new Page<>(scores, page, size, total == null ? 0 : total);
    }

    private static Score score(ResultSet rs) throws SQLException {
        String owner = rs.getString("owner");
        return new Score(rs.getString("id"), owner == null ? null : WorldJson.MODEL.fromJson(owner, Owner.class),
                WorldJson.MODEL.fromJson(rs.getString("result"), GameResult.class),
                        Instant.parse(rs.getString("died_at")));
    }
}
