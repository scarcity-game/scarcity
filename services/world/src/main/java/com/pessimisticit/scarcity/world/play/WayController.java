package com.pessimisticit.scarcity.world.play;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.pessimisticit.scarcity.world.model.InvalidAction;
import com.pessimisticit.scarcity.world.model.Position;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

/**
 * {@code GET /api/world/way} (contract: docs/actions.md, "The way there"): how an entity gets to a point or up to a
 * creature, for a client whose user points there. A read of the committed area: it takes no lock, draws nothing and
 * writes nothing.
 */
@RestController
public class WayController {

    /** Why there is no way at all. */
    private static final Set<WalkEnd> NOWHERE = Set.of(WalkEnd.NO_WAY, WalkEnd.GONE, WalkEnd.NOTHING_LEFT);

    private final AreaReader areaReader;

    WayController(AreaReader areaReader) {
        this.areaReader = areaReader;
    }

    /** The {@code way}, null when there is none. */
    @JsonInclude(JsonInclude.Include.ALWAYS)
    public record Answer(Way way) {
    }

    /**
     * The end of each leg, in order, and the length of all of them in metres; no legs when the entity is there.
     *
     * @param oneStep whether it is the one step a walk there takes now, not all the way
     */
    public record Way(List<Position> legs, double length, boolean oneStep) {

        static Way of(Position start, List<Position> legs, boolean oneStep) {
            double length = 0.0;
            Position at = start;
            for (Position end : legs) {
                length += at.distanceTo(end);
                at = end;
            }
            return new Way(legs, length, oneStep);
        }
    }

    @GetMapping(path = "/api/world/way", params = "!to", produces = MediaType.APPLICATION_JSON_VALUE)
    public Answer toPoint(@RequestParam String entity, @RequestParam double x, @RequestParam double y) {
        return plan(entity, new Goal.Point(new Position(x, y)));
    }

    @GetMapping(path = "/api/world/way", params = {"to", "to!=loot"}, produces = MediaType.APPLICATION_JSON_VALUE)
    public Answer toCreature(@RequestParam String entity, @RequestParam String to, @RequestParam String distance,
            @RequestParam(required = false) String item) {
        return plan(entity, new Goal.Creature(to, Distance.named(distance, item)));
    }

    @GetMapping(path = "/api/world/way", params = "to=loot", produces = MediaType.APPLICATION_JSON_VALUE)
    public Answer toLoot(@RequestParam String entity, @RequestParam Set<String> pickUp) {
        return plan(entity, new Goal.Collect(
                new Loot(pickUp.stream().map(Loot.Kind::named).collect(Collectors.toSet()))));
    }

    private Answer plan(String entity, Goal goal) {
        Walker walker = Walker.of(areaReader.shownWith(entity), entity);
        Course course = goal.course(walker);
        if (course.end() != null && NOWHERE.contains(course.end())) {
            return new Answer(null);
        }
        boolean oneStep = goal.isOneStep(walker);
        return new Answer(Way.of(walker.position(), oneStep
                ? course.step(walker).map(step -> List.of(step.to())).orElse(List.of()) : course.legs(), oneStep));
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

    @ExceptionHandler
    ResponseEntity<Map<String, String>> mistyped(MethodArgumentTypeMismatchException exception) {
        return error(HttpStatus.BAD_REQUEST, exception.getName() + " must be a number");
    }

    /** A parameter the goal's own checks refuse. */
    @ExceptionHandler
    ResponseEntity<Map<String, String>> malformed(IllegalArgumentException exception) {
        return error(HttpStatus.BAD_REQUEST, exception.getMessage());
    }

    private static ResponseEntity<Map<String, String>> error(HttpStatus status, String message) {
        return ResponseEntity.status(status).contentType(MediaType.APPLICATION_JSON).body(Map.of("error", message));
    }
}
