-- Login lockout (security.md#abuse-protection): the count of consecutive failed attempts, and until when login is
-- blocked. Both live on the user, so a failure is one atomic UPDATE. Expand-only: the previous version ignores them.
ALTER TABLE identity.users
    ADD COLUMN failed_login_count integer NOT NULL DEFAULT 0,
    ADD COLUMN locked_until       timestamptz,
    ADD CONSTRAINT ck_users_failed_login_count CHECK (failed_login_count >= 0);
