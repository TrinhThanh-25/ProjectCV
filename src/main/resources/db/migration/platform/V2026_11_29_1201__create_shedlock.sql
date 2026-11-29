-- ShedLock lock table (concurrency.md#scheduled-jobs). Timestamps are timestamptz, stored in UTC.
CREATE TABLE platform.shedlock
(
    name       varchar(64)  NOT NULL,
    lock_until timestamptz  NOT NULL,
    locked_at  timestamptz  NOT NULL,
    locked_by  varchar(255) NOT NULL,
    CONSTRAINT pk_shedlock_name PRIMARY KEY (name)
);
