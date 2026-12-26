package com.pessimisticit.scarcity.auth.web;
import com.pessimisticit.scarcity.auth.AuthProperties;
import com.pessimisticit.scarcity.auth.user.AuthExceptions.BadCredentialsException;
import com.pessimisticit.scarcity.auth.user.AuthExceptions.InvalidRequestException;
import com.pessimisticit.scarcity.auth.user.AuthExceptions.InvalidTokenException;
import com.pessimisticit.scarcity.auth.user.AuthExceptions.UsernameTakenException;
import java.sql.SQLTransientConnectionException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.CannotCreateTransactionException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

/**
 * Maps every error to RFC 7807 {@code application/problem+json}. The superclass covers
 * Spring MVC's own errors (malformed JSON, wrong content type, unknown path, wrong method).
 */
@RestControllerAdvice
public class ApiExceptionHandler extends ResponseEntityExceptionHandler {

    private static final Logger LOG = LoggerFactory.getLogger(ApiExceptionHandler.class);

    private final AuthProperties authProperties;

    public ApiExceptionHandler(AuthProperties authProperties) {
        this.authProperties = authProperties;
    }

    @ExceptionHandler(InvalidRequestException.class)
    ProblemDetail invalid(InvalidRequestException exception) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, "Request validation failed");
        problem.setTitle("Bad Request");
        // The records, not Map.of: a Map.of's key order changes from one JVM to the next.
        problem.setProperty("errors", exception.errors());
        return problem;
    }

    @ExceptionHandler(UsernameTakenException.class)
    ProblemDetail taken(UsernameTakenException unused) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, "Username is already taken");
    }
    @ExceptionHandler(BadCredentialsException.class)
    ProblemDetail badCredentials(BadCredentialsException unused) {
        // Must be byte-identical for unknown user and wrong password.
        return ProblemDetail.forStatusAndDetail(HttpStatus.UNAUTHORIZED, "Invalid username or password");
    }
    @ExceptionHandler(InvalidTokenException.class)
    ResponseEntity<ProblemDetail> invalidToken(InvalidTokenException exception) {
        // RFC 6750 section 3.
        String challenge = exception.missing() ? "Bearer" : "Bearer error=\"invalid_token\"";
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                .header(HttpHeaders.WWW_AUTHENTICATE, challenge)
                .body(ProblemDetail.forStatusAndDetail(HttpStatus.UNAUTHORIZED, exception.getMessage()));
    }
    @ExceptionHandler(Exception.class)
    ResponseEntity<ProblemDetail> unexpected(Exception exception) {
        if (databaseUnreachable(exception)) {
            return unavailable(exception);
        }
        LOG.error("Unhandled exception", exception);
        return ResponseEntity.internalServerError()
                .body(ProblemDetail.forStatusAndDetail(HttpStatus.INTERNAL_SERVER_ERROR, "Internal error"));
    }
    /**
     * Tells "the database cannot be reached" from every other failure. Only connection-level failures count;
     * constraint violations and other data access errors are real bugs (500). True if the exception or any cause
     * is one the pool or the transaction manager throws when no connection can be had: Spring's
     * {@link DataAccessResourceFailureException} (which includes {@code CannotGetJdbcConnectionException}),
     * {@link CannotCreateTransactionException}, or Hikari's {@link SQLTransientConnectionException}.
     */
    private static boolean databaseUnreachable(Throwable error) {
        Throwable cause = error;
        while (cause != null) {
            if (cause instanceof DataAccessResourceFailureException
                    || cause instanceof CannotCreateTransactionException
                    || cause instanceof SQLTransientConnectionException) {
                return true;
            }
            cause = cause.getCause() == cause ? null : cause.getCause();
        }
        return false;
    }

    private ResponseEntity<ProblemDetail> unavailable(Exception exception) {
        LOG.warn("Database unavailable: {}", exception.toString());
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.SERVICE_UNAVAILABLE,
                "Service temporarily unavailable, try again shortly");
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                .header(HttpHeaders.RETRY_AFTER, String.valueOf(authProperties.unavailable().retryAfter().toSeconds()))
                .body(problem);
    }
}
