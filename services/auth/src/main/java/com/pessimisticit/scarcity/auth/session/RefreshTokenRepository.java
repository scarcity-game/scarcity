package com.pessimisticit.scarcity.auth.session;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class RefreshTokenRepository {

    /** @param usedAt when it was first swapped for another; null while it is the session's newest */
    record Issued(UUID userId, UUID sessionId, Instant sessionStartedAt, Instant issuedAt, Instant usedAt) {
    }

    private final JdbcClient jdbc;

    RefreshTokenRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    void insert(RefreshToken token, Issued issued) {
        jdbc.sql("""
                        INSERT INTO auth.refresh_tokens
                            (token_hash, user_id, session_id, session_started_at, issued_at)
                        VALUES (:hash, :user, :session, :started, :issued)
                        """)
                .param("hash", token.hash())
                .param("user", issued.userId())
                .param("session", issued.sessionId())
                .param("started", issued.sessionStartedAt().atOffset(ZoneOffset.UTC))
                .param("issued", issued.issuedAt().atOffset(ZoneOffset.UTC))
                .update();
    }

    /** What is known of {@code token}, locked until the transaction ends so two renewals with it take turns. */
    Optional<Issued> lock(RefreshToken token) {
        return jdbc.sql("""
                        SELECT user_id, session_id, session_started_at, issued_at, used_at
                        FROM auth.refresh_tokens WHERE token_hash = :hash FOR UPDATE
                        """)
                .param("hash", token.hash())
                .query(RefreshTokenRepository::issued)
                .optional();
    }

    void markUsed(RefreshToken token, Instant now) {
        jdbc.sql("UPDATE auth.refresh_tokens SET used_at = :now WHERE token_hash = :hash AND used_at IS NULL")
                .param("now", now.atOffset(ZoneOffset.UTC))
                .param("hash", token.hash())
                .update();
    }

    void deleteSession(UUID sessionId) {
        jdbc.sql("DELETE FROM auth.refresh_tokens WHERE session_id = :session").param("session", sessionId).update();
    }

    /** Forgets the user's tokens issued before {@code oldest}: none of them renews anything any more. */
    void deleteIssuedBefore(UUID userId, Instant oldest) {
        jdbc.sql("DELETE FROM auth.refresh_tokens WHERE user_id = :user AND issued_at < :oldest")
                .param("user", userId)
                .param("oldest", oldest.atOffset(ZoneOffset.UTC))
                .update();
    }

    private static Issued issued(ResultSet rs, int unused) throws SQLException {
        return new Issued(rs.getObject("user_id", UUID.class), rs.getObject("session_id", UUID.class),
                instant(rs, "session_started_at"), instant(rs, "issued_at"), instant(rs, "used_at"));
    }

    private static Instant instant(ResultSet rs, String column) throws SQLException {
        OffsetDateTime time = rs.getObject(column, OffsetDateTime.class);
        return time == null ? null : time.toInstant();
    }
}
