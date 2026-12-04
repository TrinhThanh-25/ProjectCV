-- Password reset (email-verification-and-reset, ticket 04). Expand-only: a new table the previous version ignores.
-- The Reset link a User was last sent: one row per User, so a newer request replaces the older token. Only the SHA-256
-- of the 256-bit token is stored (ADR-0026).
CREATE TABLE identity.password_reset_tokens
(
    id         uuid        NOT NULL,
    user_id    uuid        NOT NULL,
    token_hash varchar(64) NOT NULL,
    expires_at timestamptz NOT NULL,
    created_at timestamptz NOT NULL,
    updated_at timestamptz NOT NULL,
    CONSTRAINT pk_password_reset_tokens_id PRIMARY KEY (id),
    CONSTRAINT uk_password_reset_tokens_user_id UNIQUE (user_id),
    CONSTRAINT uk_password_reset_tokens_token_hash UNIQUE (token_hash),
    CONSTRAINT fk_password_reset_tokens_user_id FOREIGN KEY (user_id) REFERENCES identity.users (id) ON DELETE CASCADE
);
