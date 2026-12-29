package com.pessimisticit.scarcity.world.play;

import com.pessimisticit.scarcity.world.engine.IntentRejected;
import com.pessimisticit.scarcity.world.model.InvalidAction;
import com.pessimisticit.scarcity.world.model.WorldJsonException;
import java.util.Map;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * The status of each refused intent, and of a walk or a rest that would be one (docs/actions.md, "Intents"). It comes
 * before Spring's own answer to a body that is no JSON.
 */
@Order(Ordered.HIGHEST_PRECEDENCE)
@RestControllerAdvice(assignableTypes = {IntentController.class, GoController.class, RestingController.class})
class IntentErrors {

    private final CountedIntents countedIntents;

    IntentErrors(CountedIntents countedIntents) {
        this.countedIntents = countedIntents;
    }

    @ExceptionHandler
    ResponseEntity<Map<String, String>> rejected(IntentRejected exception) {
        return error(status(exception.reason()), exception.getMessage());
    }

    @ExceptionHandler
    ResponseEntity<Map<String, String>> unknown(AreaReader.UnknownEntity exception) {
        return error(HttpStatus.NOT_FOUND, exception.getMessage());
    }

    @ExceptionHandler
    ResponseEntity<Map<String, String>> invalid(InvalidAction exception) {
        return error(HttpStatus.UNPROCESSABLE_ENTITY, exception.getMessage());
    }

    @ExceptionHandler({WorldJsonException.class, HttpMessageNotReadableException.class})
    ResponseEntity<Map<String, String>> malformed(RuntimeException exception) {
        countedIntents.malformed();
        return error(HttpStatus.BAD_REQUEST,
                exception instanceof WorldJsonException ? exception.getMessage() : "malformed body");
    }

    private static HttpStatus status(IntentRejected.Reason reason) {
        return switch (reason) {
            case UNKNOWN_ENTITY -> HttpStatus.NOT_FOUND;
            case NOT_CONTROLLED -> HttpStatus.FORBIDDEN;
            case STALE, BUSY, NOT_ACTIVE, GAME_CLOSED -> HttpStatus.CONFLICT;
            case INVALID -> HttpStatus.UNPROCESSABLE_ENTITY;
        };
    }

    private static ResponseEntity<Map<String, String>> error(HttpStatus status, String message) {
        return ResponseEntity.status(status).contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("error", message == null ? status.getReasonPhrase() : message));
    }
}
