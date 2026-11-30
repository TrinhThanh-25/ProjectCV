-- Account status (admin user management): an account is ACTIVE or SUSPENDED. A Suspension keeps its time and reason as
-- current state only (ADR-0009), so both are null exactly when the status is ACTIVE. Expand-only: the previous version
-- ignores the columns, and every existing row is ACTIVE.
ALTER TABLE identity.users
    ADD COLUMN status            varchar(20) NOT NULL DEFAULT 'ACTIVE',
    ADD COLUMN suspended_at      timestamptz,
    ADD COLUMN suspension_reason varchar(500),
    ADD CONSTRAINT ck_users_status CHECK (status IN ('ACTIVE', 'SUSPENDED')),
    ADD CONSTRAINT ck_users_suspension CHECK (
        (status = 'ACTIVE' AND suspended_at IS NULL AND suspension_reason IS NULL)
            OR (status = 'SUSPENDED' AND suspended_at IS NOT NULL AND suspension_reason IS NOT NULL));
