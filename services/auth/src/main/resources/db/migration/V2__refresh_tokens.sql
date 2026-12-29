-- One row per refresh token handed out (services/auth/AGENTS.md, "Sessions"). A session is the
-- tokens that came of one login; ending it deletes them all.
CREATE TABLE auth.refresh_tokens (
    token_hash         bytea       PRIMARY KEY,
    user_id            uuid        NOT NULL REFERENCES auth.users (id) ON DELETE CASCADE,
    session_id         uuid        NOT NULL,
    session_started_at timestamptz NOT NULL,
    issued_at          timestamptz NOT NULL,
    used_at            timestamptz
);

CREATE INDEX refresh_tokens_session_id ON auth.refresh_tokens (session_id);
CREATE INDEX refresh_tokens_user_id ON auth.refresh_tokens (user_id);
