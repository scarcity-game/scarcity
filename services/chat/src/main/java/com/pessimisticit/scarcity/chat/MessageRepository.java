package com.pessimisticit.scarcity.chat;

import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** {@code chat.messages}. All times are the database's, so that every pod agrees on them. */
@Repository
class MessageRepository {

    private static final String COLUMNS = "id, username, text, sent_at";
    private static final RowMapper<ChatMessage> MESSAGE = (row, number) -> new ChatMessage(row.getLong("id"),
            row.getString("username"), row.getString("text"),
            row.getObject("sent_at", OffsetDateTime.class).toInstant());

    private final JdbcClient jdbc;

    MessageRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /** Holds back {@code userId}'s other posts, on every pod, until the transaction ends. */
    void lockSender(String userId) {
        jdbc.sql("SELECT pg_advisory_xact_lock(hashtext('chat'), hashtext(?))").param(userId).query().singleRow();
    }

    /** How long until {@code userId} may send again under {@code limit}; empty if it may now. */
    Optional<Duration> waitFor(String userId, ChatProperties.Limit limit) {
        return jdbc.sql("""
                        SELECT extract(epoch FROM sent_at + make_interval(secs => :window) - statement_timestamp())
                        FROM chat.messages
                        WHERE user_id = :user AND sent_at > statement_timestamp() - make_interval(secs => :window)
                        ORDER BY sent_at DESC OFFSET :newer LIMIT 1
                        """)
                .param("window", seconds(limit.window()))
                .param("user", userId)
                .param("newer", limit.messages() - 1)
                .query(Double.class)
                .optional()
                .map(left -> Duration.ofMillis((long) Math.ceil(left * 1000)));
    }

    ChatMessage insert(Sender sender, MessageText messageText) {
        return jdbc.sql("INSERT INTO chat.messages (user_id, username, text, sent_at) "
                        + "VALUES (?, ?, ?, statement_timestamp()) RETURNING " + COLUMNS)
                .params(sender.userId(), sender.username(), messageText.value())
                .query(MESSAGE)
                .single();
    }

    /** The newest {@code history.size()} messages that are still kept, newest first. */
    List<ChatMessage> newest(ChatProperties.History history) {
        return jdbc.sql("SELECT " + COLUMNS + " FROM chat.messages "
                        + "WHERE sent_at > statement_timestamp() - make_interval(secs => ?) ORDER BY id DESC LIMIT ?")
                .params(seconds(history.retention()), history.size())
                .query(MESSAGE)
                .list();
    }

    /** True if there was such a message. */
    boolean delete(long id) {
        return jdbc.sql("DELETE FROM chat.messages WHERE id = ?").param(id).update() > 0;
    }

    int deleteOlderThan(Duration retention) {
        return jdbc.sql("DELETE FROM chat.messages WHERE sent_at <= statement_timestamp() - make_interval(secs => ?)")
                .param(seconds(retention))
                .update();
    }

    private static double seconds(Duration duration) {
        return duration.toMillis() / 1000.0;
    }
}
