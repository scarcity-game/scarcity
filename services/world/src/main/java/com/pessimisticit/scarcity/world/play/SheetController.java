package com.pessimisticit.scarcity.world.play;

import com.pessimisticit.scarcity.combat.CreatureSheet;
import com.pessimisticit.scarcity.world.model.rules.AreaView;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * {@code GET /api/world/sheet} (contract: docs/actions.md, "Sheet"): what an entity's numbers are and do, for the one
 * who controls it.
 */
@RestController
public class SheetController {

    private final AreaReader areaReader;

    SheetController(AreaReader areaReader) {
        this.areaReader = areaReader;
    }

    /** The caller doesn't control the entity: a 403. */
    private static final class NotControlled extends RuntimeException {

        private static final long serialVersionUID = 1L;

        NotControlled(String entity) {
            super("the caller doesn't control " + entity);
        }
    }

    @GetMapping(path = "/api/world/sheet", produces = MediaType.APPLICATION_JSON_VALUE)
    public CreatureSheet sheet(@RequestParam String entity, Authentication auth) {
        AreaView areaView = areaReader.areaOf(entity);
        if (!Callers.of(auth).equals(areaView.peek(entity).controller())) {
            throw new NotControlled(entity);
        }
        return CreatureSheet.of(areaView, entity);
    }

    @ExceptionHandler
    ResponseEntity<Map<String, String>> unknown(AreaReader.UnknownEntity exception) {
        return error(HttpStatus.NOT_FOUND, exception.getMessage());
    }

    @ExceptionHandler
    ResponseEntity<Map<String, String>> notControlled(NotControlled exception) {
        return error(HttpStatus.FORBIDDEN, exception.getMessage());
    }

    @ExceptionHandler
    ResponseEntity<Map<String, String>> missing(MissingServletRequestParameterException exception) {
        return error(HttpStatus.BAD_REQUEST, exception.getParameterName() + " is required");
    }

    private static ResponseEntity<Map<String, String>> error(HttpStatus status, String message) {
        return ResponseEntity.status(status).contentType(MediaType.APPLICATION_JSON).body(Map.of("error", message));
    }
}
