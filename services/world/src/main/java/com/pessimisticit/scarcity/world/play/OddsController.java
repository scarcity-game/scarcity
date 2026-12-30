package com.pessimisticit.scarcity.world.play;

import com.pessimisticit.scarcity.combat.StrikeOdds;
import com.pessimisticit.scarcity.combat.Threats;
import com.pessimisticit.scarcity.combat.ThrowOdds;
import com.pessimisticit.scarcity.world.model.InvalidAction;
import com.pessimisticit.scarcity.world.model.rules.Actor;
import com.pessimisticit.scarcity.world.model.rules.AreaView;
import java.util.List;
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
 * {@code GET /api/world/odds/strike}, {@code …/throw} and {@code …/threats} (contract: docs/actions.md, "Odds"): what a
 * strike or a throw would draw, and how dangerous each creature in sight is.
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

    /** The 200 body of {@link #threats}, as of the area's {@code time}. */
    public record ThreatsInSight(double time, List<Threats.Threat> threats) {
    }

    @GetMapping(path = "/api/world/odds/threats", produces = MediaType.APPLICATION_JSON_VALUE)
    public ThreatsInSight threats(@RequestParam String entity) {
        AreaView shown = areaReader.inSight(entity);
        return new ThreatsInSight(shown.time(), new Threats(new Actor(entity, shown.peek(entity), shown)).all());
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
