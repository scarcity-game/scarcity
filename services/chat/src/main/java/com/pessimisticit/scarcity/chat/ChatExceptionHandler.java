package com.pessimisticit.scarcity.chat;

import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
class ChatExceptionHandler {

    @ExceptionHandler
    ProblemDetail invalidText(InvalidTextException refused) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, refused.getMessage());
    }

    /** {@code Retry-After} is whole seconds, rounded up so that a retry then is let through. */
    @ExceptionHandler
    ResponseEntity<ProblemDetail> tooMany(TooManyMessagesException refused) {
        long seconds = Math.max(1, refused.retryAfter().plusMillis(999).toSeconds());
        return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
                .header(HttpHeaders.RETRY_AFTER, Long.toString(seconds))
                .body(ProblemDetail.forStatusAndDetail(HttpStatus.TOO_MANY_REQUESTS, refused.getMessage()));
    }
}
