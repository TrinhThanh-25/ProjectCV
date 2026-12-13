-- The Pending email of an Email change (profile-and-avatar, ticket 03). Expand-only: a new table.
-- It mirrors email_verification_codes: one row per User, so a newer request replaces the older one. Only an
-- HMAC-SHA256 of the code is stored (ADR-0026). `attempts` counts the wrong guesses made against this code.
-- pending_email is not unique and reserves nothing: anyone may register with it before it is proven.
CREATE TABLE email_change_codes
(
    id            uuid         NOT NULL,
    user_id       uuid         NOT NULL,
    pending_email varchar(254) NOT NULL,
    code_hash     varchar(64)  NOT NULL,
    expires_at    timestamptz  NOT NULL,
    attempts      integer      NOT NULL DEFAULT 0,
    created_at    timestamptz  NOT NULL,
    updated_at    timestamptz  NOT NULL,
    CONSTRAINT pk_email_change_codes_id PRIMARY KEY (id),
    CONSTRAINT uk_email_change_codes_user_id UNIQUE (user_id),
    CONSTRAINT fk_email_change_codes_user_id FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE,
    CONSTRAINT ck_email_change_codes_attempts CHECK (attempts >= 0)
);
