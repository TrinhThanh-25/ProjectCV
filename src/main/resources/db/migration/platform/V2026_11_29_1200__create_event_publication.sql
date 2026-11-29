-- Spring Modulith event publication registry (architecture.md#cross-module-communication). Same shape as
-- Modulith's JDBC schema v2 for PostgreSQL, created here so Flyway owns it (schema initialisation is off).
-- Modulith's Flyway support runs a module's migrations on the default schema, so the first migration of a module
-- creates the module's schema and every statement qualifies its objects.
-- Completed publications are updated in place, so there is no archive table.
CREATE SCHEMA IF NOT EXISTS platform;

CREATE TABLE platform.event_publication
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

CREATE INDEX ix_event_publication_serialized_event ON platform.event_publication USING hash (serialized_event);
CREATE INDEX ix_event_publication_completion_date ON platform.event_publication (completion_date);
