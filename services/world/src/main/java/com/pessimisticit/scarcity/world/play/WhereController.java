package com.pessimisticit.scarcity.world.play;

import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** {@code GET /api/world/where} (contract: docs/actions.md, "Where an entity is"). */
@RestController
public class WhereController {

    private final AreaReader areaReader;

    WhereController(AreaReader areaReader) {
        this.areaReader = areaReader;
    }

    @GetMapping(path = "/api/world/where", produces = MediaType.APPLICATION_JSON_VALUE)
    public AreaReader.Place where(@RequestParam String entity, @RequestParam(required = false) String from) {
        return areaReader.placeOf(entity, from);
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
