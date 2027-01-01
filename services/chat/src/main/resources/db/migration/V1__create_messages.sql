-- The chat room (docs/chat.md).
CREATE TABLE messages (
    id       bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    user_id  text        NOT NULL,
    username text        NOT NULL,
    text     text        NOT NULL,
    sent_at  timestamptz NOT NULL
);

-- The rate limit counts one user's recent messages.
CREATE INDEX messages_user_sent_at ON messages (user_id, sent_at);
-- Expiry deletes by age. The history reads the primary key backwards.
CREATE INDEX messages_sent_at ON messages (sent_at);
