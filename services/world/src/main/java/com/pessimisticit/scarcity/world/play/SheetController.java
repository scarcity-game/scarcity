package com.pessimisticit.scarcity.world.play;

import com.pessimisticit.scarcity.combat.CreatureSheet;
import com.pessimisticit.scarcity.world.model.rules.Catalogue;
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
 * {@code GET /api/world/sheet} (contract: docs/actions.md, "Sheet"): what an entity's numbers are and do, for
 * whoever is served the entity.
 */
@RestController
public class SheetController {

    private final AreaReader areaReader;
    private final Catalogue catalogue;

    SheetController(AreaReader areaReader, Catalogue catalogue) {
        this.areaReader = areaReader;
        this.catalogue = catalogue;
    }

    @GetMapping(path = "/api/world/sheet", produces = MediaType.APPLICATION_JSON_VALUE)
    public CreatureSheet sheet(@RequestParam String entity) {
        return CreatureSheet.of(areaReader.areaOf(entity), entity, catalogue);
    }

    @ExceptionHandler
    ResponseEntity<Map<String, String>> unknown(AreaReader.UnknownEntity exception) {
        return error(HttpStatus.NOT_FOUND, exception.getMessage());
    }

    @ExceptionHandler
    ResponseEntity<Map<String, String>> missing(MissingServletRequestParameterException exception) {
        return error(HttpStatus.BAD_REQUEST, exception.getParameterName() + " is required");
    }

    private static ResponseEntity<Map<String, String>> error(HttpStatus status, String message) {
        return ResponseEntity.status(status).contentType(MediaType.APPLICATION_JSON).body(Map.of("error", message));
    }
}
