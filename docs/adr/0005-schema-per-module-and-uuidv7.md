# ADR-0005: One PostgreSQL schema per module, UUIDv7 keys, Flyway

- Status: Accepted
- Amended by: draft ADR "One schema and one Flyway history" (the schema-per-module part; UUIDv7 stays)
- Date: 2026-11-29
- Amended: 2026-12-04, see the note below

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

## Note (2026-12-04)
A module's schema name may differ from the module name, to avoid a PostgreSQL reserved word: `user` uses `identity`, and `order` will use `orders`. The schema of each module is listed in [architecture.md](../standards/architecture.md#modules). The rule stays one schema per module. Renaming `identity` was rejected: it touches every `user` migration and most test SQL, as the plural rename did (error [0082](../error-log/0082-plural-rename-missed-dynamic-sql.md)).
