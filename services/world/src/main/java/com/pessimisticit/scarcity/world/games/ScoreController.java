package com.pessimisticit.scarcity.world.games;

import com.pessimisticit.scarcity.resourcemodel.Page;
import com.pessimisticit.scarcity.resourcemodel.api.Paging;
import com.pessimisticit.scarcity.world.db.GameScores;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** {@code GET /api/world/scores} (contract: docs/games.md, "High scores"; #1626). */
@RestController
public class ScoreController {

    private final GameScores gameScores;

    ScoreController(GameScores gameScores) {
        this.gameScores = gameScores;
    }

    @GetMapping(path = "/api/world/scores", produces = MediaType.APPLICATION_JSON_VALUE)
    public Page<GameScores.Score> scores(@RequestParam Map<String, String> params) {
        Paging paging = Paging.of(params);
        return gameScores.best(paging.page(), paging.size());
    }

    @ExceptionHandler(IllegalArgumentException.class)
    ResponseEntity<Map<String, String>> badRequest(IllegalArgumentException ex) {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("error", ex.getMessage()));
    }
}
