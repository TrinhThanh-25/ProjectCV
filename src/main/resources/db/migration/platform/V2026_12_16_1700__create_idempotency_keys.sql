-- Idempotency store (concurrency.md#idempotent-requests). Timestamps are timestamptz, stored in UTC.
-- No foreign key to users: the table belongs to platform and a key expires within a day.
CREATE TABLE idempotency_keys
(
    user_id      uuid         NOT NULL,
    key          uuid         NOT NULL,
    request_hash char(64)     NOT NULL,
    response     jsonb,
    expires_at   timestamptz  NOT NULL,
    created_at   timestamptz  NOT NULL,
    CONSTRAINT pk_idempotency_keys PRIMARY KEY (user_id, key)
);

CREATE INDEX ix_idempotency_keys_expires_at ON idempotency_keys (expires_at);
