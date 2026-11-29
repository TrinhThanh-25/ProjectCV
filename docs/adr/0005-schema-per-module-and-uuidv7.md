# ADR-0005: One PostgreSQL schema per module, UUIDv7 keys, Flyway

- Status: Accepted
- Date: 2026-11-29

## Context
Module boundaries should be visible in the database as well. Rows are referenced across modules and inside event payloads before they are inserted.

## Decision
- One schema per module, with foreign keys only within a schema. References across modules use plain UUID columns.
- UUIDv7 primary keys generated in the application.
- Flyway SQL migrations, one location per module, with timestamped versions.
- `ddl-auto=validate`.
- Rules: [persistence.md](../standards/persistence.md).

## Rejected alternatives
- **A single `public` schema with table-name prefixes:** ownership is not visible in the database.
- **`BIGINT` keys:** guessable, leak counts in URLs, and are only known after insert.
- **Liquibase:** heavier than needed.
