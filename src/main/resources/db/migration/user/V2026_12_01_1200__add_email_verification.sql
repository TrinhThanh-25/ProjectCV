-- Email verification (email-verification-and-reset). Expand-only: the previous version ignores the new column and
-- table, and every existing User starts unverified.
ALTER TABLE identity.users
    ADD COLUMN email_verified_at timestamptz;

-- The Verification code a User was last sent: one row per User, so a newer code replaces the older one. Only an
-- HMAC-SHA256 of the code is stored, with a server-side secret (ADR-0026): a plain hash of a 6-digit number would be
-- reversed in milliseconds. `attempts` counts the guesses made against this code.
CREATE TABLE identity.email_verification_codes
(
    id         uuid        NOT NULL,
    user_id    uuid        NOT NULL,
    code_hash  varchar(64) NOT NULL,
    expires_at timestamptz NOT NULL,
    attempts   integer     NOT NULL DEFAULT 0,
    created_at timestamptz NOT NULL,
    updated_at timestamptz NOT NULL,
    CONSTRAINT pk_email_verification_codes_id PRIMARY KEY (id),
    CONSTRAINT uk_email_verification_codes_user_id UNIQUE (user_id),
    CONSTRAINT fk_email_verification_codes_user_id FOREIGN KEY (user_id) REFERENCES identity.users (id) ON DELETE CASCADE,
    CONSTRAINT ck_email_verification_codes_attempts CHECK (attempts >= 0)
);
