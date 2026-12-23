CREATE TABLE auth_session (
    id UUID PRIMARY KEY,

    user_id BIGINT NOT NULL
        REFERENCES users(id)
        ON DELETE CASCADE,

    created_at TIMESTAMPTZ NOT NULL,

    expires_at TIMESTAMPTZ NOT NULL,

    revoked_at TIMESTAMPTZ,

    CONSTRAINT chk_auth_session_expiration
        CHECK (expires_at > created_at)
);

CREATE TABLE auth_refresh_token (
    token_hash VARCHAR(64) PRIMARY KEY,

    session_id UUID NOT NULL
        REFERENCES auth_session(id)
        ON DELETE CASCADE,

    created_at TIMESTAMPTZ NOT NULL,

    used_at TIMESTAMPTZ,

    CONSTRAINT chk_refresh_token_hash
        CHECK (token_hash ~ '^[0-9a-f]{64}$')
);

CREATE INDEX idx_auth_session_user
    ON auth_session(user_id);

CREATE INDEX idx_auth_session_expiration
    ON auth_session(expires_at);

CREATE INDEX idx_auth_refresh_token_session
    ON auth_refresh_token(session_id);

CREATE UNIQUE INDEX idx_auth_refresh_token_active
    ON auth_refresh_token(session_id)
    WHERE used_at IS NULL;