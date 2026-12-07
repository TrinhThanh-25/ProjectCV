-- The identity module's accounts, their roles, Sessions and refresh tokens. The table is `users`, because `user` is a
-- reserved word (persistence.md).

CREATE TABLE users
(
    id            uuid         NOT NULL,
    email         varchar(254) NOT NULL,
    password_hash varchar(255) NOT NULL,
    display_name  varchar(100) NOT NULL,
    created_at    timestamptz  NOT NULL,
    updated_at    timestamptz  NOT NULL,
    created_by    uuid,
    updated_by    uuid,
    version       bigint       NOT NULL,
    CONSTRAINT pk_users_id PRIMARY KEY (id),
    -- The application stores the address trimmed and in lower case, so a plain unique constraint is the rule.
    CONSTRAINT uk_users_email UNIQUE (email)
);

CREATE TABLE user_roles
(
    user_id uuid        NOT NULL,
    role    varchar(20) NOT NULL,
    CONSTRAINT pk_user_roles_user_id_role PRIMARY KEY (user_id, role),
    CONSTRAINT fk_user_roles_user_id FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE,
    CONSTRAINT ck_user_roles_role CHECK (role IN ('BUYER', 'SELLER', 'ADMIN'))
);

-- One sign-in on one device. It lasts until it is logged out, revoked or idle for 30 days. No IP address is stored.
CREATE TABLE sessions
(
    id           uuid         NOT NULL,
    user_id      uuid         NOT NULL,
    user_agent   varchar(512),
    last_used_at timestamptz  NOT NULL,
    expires_at   timestamptz  NOT NULL,
    revoked_at   timestamptz,
    created_at   timestamptz  NOT NULL,
    updated_at   timestamptz  NOT NULL,
    created_by   uuid,
    updated_by   uuid,
    version      bigint       NOT NULL,
    CONSTRAINT pk_sessions_id PRIMARY KEY (id),
    CONSTRAINT fk_sessions_user_id FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE
);

CREATE INDEX ix_sessions_user_id ON sessions (user_id);
CREATE INDEX ix_sessions_expires_at ON sessions (expires_at);
CREATE INDEX ix_sessions_revoked_at ON sessions (revoked_at) WHERE revoked_at IS NOT NULL;

-- Every refresh token a Session has had. A used token stays, so presenting it again is recognised as reuse. Only the
-- SHA-256 of the opaque token is stored.
CREATE TABLE refresh_tokens
(
    id         uuid        NOT NULL,
    session_id uuid        NOT NULL,
    token_hash varchar(64) NOT NULL,
    used_at    timestamptz,
    created_at timestamptz NOT NULL,
    updated_at timestamptz NOT NULL,
    CONSTRAINT pk_refresh_tokens_id PRIMARY KEY (id),
    CONSTRAINT uk_refresh_tokens_token_hash UNIQUE (token_hash),
    CONSTRAINT fk_refresh_tokens_session_id FOREIGN KEY (session_id) REFERENCES sessions (id) ON DELETE CASCADE
);

CREATE INDEX ix_refresh_tokens_session_id ON refresh_tokens (session_id);
