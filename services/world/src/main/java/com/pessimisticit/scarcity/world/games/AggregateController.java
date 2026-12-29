package com.pessimisticit.scarcity.world.games;

import com.pessimisticit.scarcity.world.db.GameAggregates;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * {@code GET /api/world/games/{id}/aggregates} and {@code GET /api/world/games/totals} (contract: docs/games.md,
 * "Totals and notable events"; #584).
 */
@RestController
public class AggregateController {

    private static final String PREFIX = "/api/world/games/";

    /** A page of games, as the resource API gives them at most. */
    private static final int MAX_GAMES = 200;

    private final GameAggregates gameAggregates;

    AggregateController(GameAggregates gameAggregates) {
        this.gameAggregates = gameAggregates;
    }

    @GetMapping(path = PREFIX + "{gameId}/aggregates", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<?> of(@PathVariable String gameId) {
        return gameAggregates.of(gameId).<ResponseEntity<?>>map(ResponseEntity::ok)
                .orElseGet(() -> error(HttpStatus.NOT_FOUND, "unknown game " + gameId));
    }

    @GetMapping(path = PREFIX + "totals", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<?> totals(@RequestParam("game") List<String> gameIds) {
        if (gameIds.size() > MAX_GAMES) {
            return error(HttpStatus.BAD_REQUEST, "game: at most " + MAX_GAMES + ", not " + gameIds.size());
        }
        return ResponseEntity.ok(Map.of("items", gameAggregates.totals(gameIds)));
    }

    private static ResponseEntity<Map<String, String>> error(HttpStatus status, String message) {
        return ResponseEntity.status(status).contentType(MediaType.APPLICATION_JSON).body(Map.of("error", message));
    }
}
