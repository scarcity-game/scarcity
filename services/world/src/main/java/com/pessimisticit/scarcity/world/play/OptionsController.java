package com.pessimisticit.scarcity.world.play;

import com.pessimisticit.scarcity.world.model.rules.Actor;
import com.pessimisticit.scarcity.world.model.rules.AreaView;
import com.pessimisticit.scarcity.world.model.rules.Catalogue;
import com.pessimisticit.scarcity.world.model.rules.Option;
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
 * {@code GET /api/world/options} (contract: docs/actions.md, "Options"): what an entity could do from where it stands,
 * as far as the player sees.
 */
@RestController
class OptionsController {

    private final AreaReader areaReader;
    private final Catalogue catalogue;

    OptionsController(AreaReader areaReader, Catalogue catalogue) {
        this.areaReader = areaReader;
        this.catalogue = catalogue;
    }

    /**
     * The 200 body.
     *
     * @param time the area's game time, which the options are as of
     */
    record Options(double time, List<Option> options) {
    }

    @GetMapping(path = "/api/world/options", produces = MediaType.APPLICATION_JSON_VALUE)
    Options options(@RequestParam String entity) {
        AreaView shown = areaReader.inSight(entity);
        return new Options(shown.time(), catalogue.options(new Actor(entity, shown.peek(entity), shown)));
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
