package com.pessimisticit.scarcity.world.play;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.pessimisticit.scarcity.pathfinding.Footing;
import com.pessimisticit.scarcity.pathfinding.Pathfinder;
import com.pessimisticit.scarcity.resourcemodel.ResourceStore;
import com.pessimisticit.scarcity.world.db.AreaRepository;
import com.pessimisticit.scarcity.world.model.Position;
import com.pessimisticit.scarcity.world.model.rules.AreaView;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

/**
 * {@code GET /api/world/way} (contract: docs/actions.md, "The way to a point"): how an entity gets to a point, for a
 * client whose user clicks there. A read of the committed area: it takes no lock, draws nothing and writes nothing.
 */
@RestController
public class WayController {

    private final ResourceStore resourceStore;
    private final AreaRepository areaRepository;
    private final TransactionTemplate readOnly;

    WayController(ResourceStore resourceStore, AreaRepository areaRepository,
            PlatformTransactionManager transactionManager) {
        this.resourceStore = resourceStore;
        this.areaRepository = areaRepository;
        this.readOnly = new TransactionTemplate(transactionManager);
        this.readOnly.setReadOnly(true);
        this.readOnly.setIsolationLevel(TransactionDefinition.ISOLATION_REPEATABLE_READ);
    }

    /** The {@code way}, null when there is none. */
    @JsonInclude(JsonInclude.Include.ALWAYS)
    public record Answer(Way way) {
    }

    /** The end of each leg, in order, and the length of all of them in metres; no legs when the entity is there. */
    public record Way(List<Position> legs, double length) {

        static Way of(Position start, List<Position> legs) {
            double length = 0.0;
            Position at = start;
            for (Position end : legs) {
                length += at.distanceTo(end);
                at = end;
            }
            return new Way(legs, length);
        }
    }

    /** A request that has no answer, with the status that says why. */
    private static final class Refused extends RuntimeException {

        private static final long serialVersionUID = 1L;
        private final HttpStatus status;

        Refused(HttpStatus status, String message) {
            super(message);
            this.status = status;
        }
    }

    @GetMapping(path = "/api/world/way", produces = MediaType.APPLICATION_JSON_VALUE)
    public Answer way(@RequestParam String entity, @RequestParam double x, @RequestParam double y) {
        if (!Double.isFinite(x) || !Double.isFinite(y)) {
            throw new Refused(HttpStatus.BAD_REQUEST, "x and y must be finite numbers");
        }
        Position picked = new Position(x, y);
        return readOnly.execute(_ -> plan(entity, picked));
    }

    private Answer plan(String entity, Position picked) {
        // The player's view, never the true area: a way round a wall or a creature nobody has seen would tell of it.
        AreaView shown = areaRepository.loadShown(resourceStore.areaOf(entity).orElseThrow(() -> unknown(entity)));
        if (!shown.exists(entity)) {
            throw unknown(entity);
        }
        if (shown.peek(entity).speed() == null) {
            throw new Refused(HttpStatus.UNPROCESSABLE_ENTITY, "speed: the entity has none, so it can't step");
        }
        return new Answer(new Footing(shown, entity).at(picked)
                .flatMap(stand -> new Pathfinder(shown, entity).path(stand))
                .map(legs -> Way.of(shown.peek(entity).position(), legs)).orElse(null));
    }

    private static Refused unknown(String entity) {
        return new Refused(HttpStatus.NOT_FOUND, "unknown entity " + entity);
    }

    @ExceptionHandler
    ResponseEntity<Map<String, String>> refused(Refused exception) {
        return error(exception.status, exception.getMessage());
    }

    @ExceptionHandler
    ResponseEntity<Map<String, String>> missing(MissingServletRequestParameterException exception) {
        return error(HttpStatus.BAD_REQUEST, exception.getParameterName() + " is required");
    }

    @ExceptionHandler
    ResponseEntity<Map<String, String>> mistyped(MethodArgumentTypeMismatchException exception) {
        return error(HttpStatus.BAD_REQUEST, exception.getName() + " must be a number");
    }

    private static ResponseEntity<Map<String, String>> error(HttpStatus status, String message) {
        return ResponseEntity.status(status).contentType(MediaType.APPLICATION_JSON).body(Map.of("error", message));
    }
}
