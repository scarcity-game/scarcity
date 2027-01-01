package com.pessimisticit.scarcity.chat;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/**
 * {@code chat.messages} and every revision of their text, {@code chat.revisions}. All times are the database's, so that
 * every pod agrees on them.
 */
@Repository
class MessageRepository {

    /** Each message with its latest text. */
    private static final String MESSAGES = """
            SELECT m.id, m.revision, m.speaker, CASE WHEN m.deleted_at IS NULL THEN t.text END AS text, m.sent_at,
                   CASE WHEN t.revision > 1 THEN t.written_at END AS edited_at, m.deleted_at
            FROM chat.messages m CROSS JOIN LATERAL
                 (SELECT revision, text, written_at FROM chat.revisions
                  WHERE message_id = m.id ORDER BY revision DESC LIMIT 1) t
            """;
    /** Still kept, given the retention in seconds. */
    private static final String KEPT = "m.sent_at > statement_timestamp() - make_interval(secs => ?)";
    private static final RowMapper<ChatMessage> MESSAGE = (row, number) -> new ChatMessage(row.getLong("id"),
            row.getInt("revision"), row.getString("speaker"), row.getString("text"), instant(row, "sent_at"),
            instant(row, "edited_at"), instant(row, "deleted_at"));

    private final JdbcClient jdbc;

    MessageRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /** Holds back {@code userId}'s other posts and edits, on every pod, until the transaction ends. */
    void lockSender(String userId) {
        jdbc.sql("SELECT pg_advisory_xact_lock(hashtext('chat'), hashtext(?))").param(userId).query().singleRow();
    }

    /** How long until {@code userId} may write again under {@code limit}; empty if it may now. */
    Optional<Duration> waitFor(String userId, ChatProperties.Limit limit) {
        return jdbc.sql("""
                        SELECT extract(epoch FROM written_at + make_interval(secs => :window) - statement_timestamp())
                        FROM chat.revisions
                        WHERE user_id = :user AND written_at > statement_timestamp() - make_interval(secs => :window)
                        ORDER BY written_at DESC OFFSET :newer LIMIT 1
                        """)
                .param("window", seconds(limit.window()))
                .param("user", userId)
                .param("newer", limit.messages() - 1)
                .query(Double.class)
                .optional()
                .map(left -> Duration.ofMillis((long) Math.ceil(left * 1000)));
    }

    /** The new message's id. */
    long insert(String gameId, Sender sender, MessageText messageText) {
        return jdbc.sql("""
                        WITH message AS (
                            INSERT INTO chat.messages (game_id, user_id, speaker, revision, sent_at)
                            VALUES (?, ?, ?, 1, statement_timestamp()) RETURNING id, revision, user_id, sent_at)
                        INSERT INTO chat.revisions (message_id, revision, user_id, text, written_at)
                        SELECT id, revision, user_id, ?, sent_at FROM message RETURNING message_id
                        """)
                .params(gameId, sender.userId(), sender.speaker(), messageText.value())
                .query(Long.class)
                .single();
    }

    /**
     * The sender's user id of a kept message of the game, whose row is then locked until the transaction ends; empty
     * if the game has no such message. Read the message after this, to see what whoever held the lock before did.
     */
    Optional<String> lock(String gameId, long id, Duration retention) {
        return jdbc.sql("SELECT user_id FROM chat.messages m WHERE id = ? AND game_id = ? AND " + KEPT
                        + " FOR UPDATE")
                .params(id, gameId, seconds(retention))
                .query(String.class)
                .optional();
    }

    ChatMessage get(long id) {
        return jdbc.sql(MESSAGES + "WHERE m.id = ?").param(id).query(MESSAGE).single();
    }

    /** Gives a locked message its next revision, with this text. */
    void addRevision(long id, MessageText messageText) {
        jdbc.sql("""
                        WITH message AS (
                            UPDATE chat.messages SET revision = revision + 1 WHERE id = ?
                            RETURNING id, revision, user_id)
                        INSERT INTO chat.revisions (message_id, revision, user_id, text, written_at)
                        SELECT id, revision, user_id, ?, statement_timestamp() FROM message
                        """)
                .params(id, messageText.value())
                .update();
    }

    /** Gives a locked message its next, deleted, revision; its earlier ones stay. */
    void markDeleted(long id) {
        jdbc.sql("UPDATE chat.messages SET revision = revision + 1, deleted_at = statement_timestamp() WHERE id = ?")
                .param(id)
                .update();
    }

    /** The game's newest {@code history.size()} messages that are still kept, newest first. */
    List<ChatMessage> newest(String gameId, ChatProperties.History history) {
        return jdbc.sql(MESSAGES + "WHERE m.game_id = ? AND " + KEPT + " ORDER BY m.id DESC LIMIT ?")
                .params(gameId, seconds(history.retention()), history.size())
                .query(MESSAGE)
                .list();
    }

    /** Empty if the game has no such message: a kept one has at least one revision. */
    Optional<MessageHistory> historyOf(String gameId, long id, Duration retention) {
        List<Row> rows = jdbc.sql("SELECT t.revision, t.text, t.written_at, m.deleted_at FROM chat.messages m "
                        + "JOIN chat.revisions t ON t.message_id = m.id WHERE m.id = ? AND m.game_id = ? AND " + KEPT
                        + " ORDER BY t.revision")
                .params(id, gameId, seconds(retention))
                .query((row, number) -> new Row(
                        new Revision(row.getInt("revision"), row.getString("text"), instant(row, "written_at")),
                        instant(row, "deleted_at")))
                .list();
        return rows.stream().findFirst()
                .map(first -> new MessageHistory(rows.stream().map(Row::revision).toList(), first.deletedAt()));
    }

    /** Their revisions go with them. */
    int deleteOlderThan(Duration retention) {
        return jdbc.sql("DELETE FROM chat.messages WHERE sent_at <= statement_timestamp() - make_interval(secs => ?)")
                .param(seconds(retention))
                .update();
    }

    private static double seconds(Duration duration) {
        return duration.toMillis() / 1000.0;
    }

    private static Instant instant(ResultSet row, String column) throws SQLException {
        OffsetDateTime time = row.getObject(column, OffsetDateTime.class);
        return time == null ? null : time.toInstant();
    }

    private record Row(Revision revision, Instant deletedAt) {
    }
}
