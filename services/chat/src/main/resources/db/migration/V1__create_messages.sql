-- The chat rooms, one per game (docs/chat.md).
CREATE TABLE messages (
    id         bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    game_id    text        NOT NULL,
    user_id    text        NOT NULL,
    username   text        NOT NULL,
    version    integer     NOT NULL,
    sent_at    timestamptz NOT NULL,
    deleted_at timestamptz
);

-- Every text a message has had, by the version it became the text. A deletion adds none.
CREATE TABLE texts (
    message_id bigint      NOT NULL REFERENCES messages ON DELETE CASCADE,
    version    integer     NOT NULL,
    user_id    text        NOT NULL,
    text       text        NOT NULL,
    written_at timestamptz NOT NULL,
    PRIMARY KEY (message_id, version)
);

-- The rate limit counts one user's recent posts and edits.
CREATE INDEX texts_user_written_at ON texts (user_id, written_at);
-- A game's newest messages are read from this backwards.
CREATE INDEX messages_game_id ON messages (game_id, id);
-- Expiry deletes by age.
CREATE INDEX messages_sent_at ON messages (sent_at);
