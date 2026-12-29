package com.pessimisticit.scarcity.auth.web;

import static org.assertj.core.api.Assertions.assertThat;

import com.pessimisticit.scarcity.auth.AuthProperties;
import java.sql.SQLTransientConnectionException;
import java.time.Duration;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.QueryTimeoutException;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.CannotGetJdbcConnectionException;
import org.springframework.transaction.CannotCreateTransactionException;

class ApiExceptionHandlerTest {

    private final ApiExceptionHandler handler = new ApiExceptionHandler(new AuthProperties(null, null, null,
            new AuthProperties.Unavailable(Duration.ofSeconds(3)), null));

    @Test
    void connectionFailuresAre503WithRetryAfter() {
        SQLTransientConnectionException hikari = new SQLTransientConnectionException("pool timeout");
        for (Exception e : new Exception[] {
                new CannotGetJdbcConnectionException("no connection", hikari),
                new DataAccessResourceFailureException("down"),
                new CannotCreateTransactionException("no tx", hikari),
                new RuntimeException("wrapped", hikari)}) {
            ResponseEntity<ProblemDetail> response = handler.unexpected(e);
            assertThat(response.getStatusCode().value()).as(e.toString()).isEqualTo(503);
            assertThat(response.getHeaders().getFirst("Retry-After")).isEqualTo("3");
            assertThat(response.getBody().getStatus()).isEqualTo(503);
        }
    }

    @Test
    void constraintViolationsAndOtherBugsStay500() {
        for (Exception e : new Exception[] {
                new DataIntegrityViolationException("not null violated"),
                new QueryTimeoutException("slow query"),
                new IllegalStateException("bug")}) {
            ResponseEntity<ProblemDetail> response = handler.unexpected(e);
            assertThat(response.getStatusCode().value()).as(e.toString()).isEqualTo(500);
            assertThat(response.getHeaders().containsHeader("Retry-After")).isFalse();
        }
    }
}
