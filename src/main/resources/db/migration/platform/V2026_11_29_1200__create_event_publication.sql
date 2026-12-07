-- Spring Modulith event publication registry (architecture.md#cross-module-communication). Same shape as
-- Modulith's JDBC schema v2 for PostgreSQL, created here so Flyway owns it (schema initialisation is off).
-- Completed publications are updated in place, so there is no archive table.

CREATE TABLE event_publication
(
    id                     uuid        NOT NULL,
    listener_id            text        NOT NULL,
    event_type             text        NOT NULL,
    serialized_event       text        NOT NULL,
    publication_date       timestamptz NOT NULL,
    completion_date        timestamptz,
    status                 text,
    completion_attempts    integer,
    last_resubmission_date timestamptz,
    CONSTRAINT pk_event_publication_id PRIMARY KEY (id)
);

CREATE INDEX ix_event_publication_serialized_event ON event_publication USING hash (serialized_event);
CREATE INDEX ix_event_publication_completion_date ON event_publication (completion_date);
