package com.pessimisticit.scarcity.world.play;

import com.pessimisticit.scarcity.combat.StrikeOdds;
import com.pessimisticit.scarcity.combat.ThrowOdds;
import com.pessimisticit.scarcity.world.model.InvalidAction;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * {@code GET /api/world/odds/strike} and {@code …/throw} (contract: docs/actions.md, "Odds"): what a strike or a
 * throw would draw.
 */
@RestController
public class OddsController {

    private final AreaReader areaReader;

    OddsController(AreaReader areaReader) {
        this.areaReader = areaReader;
    }

    @GetMapping(path = "/api/world/odds/strike", produces = MediaType.APPLICATION_JSON_VALUE)
    public StrikeOdds strike(@RequestParam String striker, @RequestParam String target) {
        return StrikeOdds.of(areaReader.areaOf(striker, target), striker, target);
    }

    @GetMapping(path = "/api/world/odds/throw", produces = MediaType.APPLICATION_JSON_VALUE)
    public ThrowOdds thrown(@RequestParam String thrower, @RequestParam String target, @RequestParam String item) {
        return ThrowOdds.of(areaReader.areaOf(thrower, target), thrower, target, item);
    }

    @ExceptionHandler
    ResponseEntity<Map<String, String>> unknown(AreaReader.UnknownEntity exception) {
        return error(HttpStatus.NOT_FOUND, exception.getMessage());
    }

    @ExceptionHandler
    ResponseEntity<Map<String, String>> invalid(InvalidAction exception) {
        return error(HttpStatus.UNPROCESSABLE_ENTITY, exception.getMessage());
    }

    @ExceptionHandler
    ResponseEntity<Map<String, String>> missing(MissingServletRequestParameterException exception) {
        return error(HttpStatus.BAD_REQUEST, exception.getParameterName() + " is required");
    }

    private static ResponseEntity<Map<String, String>> error(HttpStatus status, String message) {
        return ResponseEntity.status(status).contentType(MediaType.APPLICATION_JSON).body(Map.of("error", message));
    }
}
