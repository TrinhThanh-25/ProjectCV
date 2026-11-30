-- Google sign-in (google-sign-in, ticket 01). Expand-only: existing rows keep their password hash, and the previous
-- version of the application never reads the new table.
-- A User who signed up with Google has no password until they set one with a Password reset.
ALTER TABLE identity.users
    ALTER COLUMN password_hash DROP NOT NULL;

-- The one Google account tied to a User, keyed by the Google `sub` and not by email. No Google email is stored.
CREATE TABLE identity.google_accounts
(
    id         uuid         NOT NULL,
    user_id    uuid         NOT NULL,
    google_sub varchar(255) NOT NULL,
    created_at timestamptz  NOT NULL,
    updated_at timestamptz  NOT NULL,
    created_by uuid,
    updated_by uuid,
    version    bigint       NOT NULL,
    CONSTRAINT pk_google_accounts_id PRIMARY KEY (id),
    CONSTRAINT uk_google_accounts_user_id UNIQUE (user_id),
    CONSTRAINT uk_google_accounts_google_sub UNIQUE (google_sub),
    CONSTRAINT ck_google_accounts_google_sub CHECK (btrim(google_sub) <> ''),
    CONSTRAINT fk_google_accounts_user_id FOREIGN KEY (user_id) REFERENCES identity.users (id) ON DELETE CASCADE
);
