# ADR (draft): One schema and one Flyway history

- Status: Accepted
- Date: 2026-12-07
- Related: [Identity owns accounts and the access token](draft-identity-owns-accounts-and-the-access-token.md) and [Error codes may be renamed with approval](draft-error-codes-may-be-renamed-with-approval.md), decided in the same refactor (`.scratch/identity-module`).
- Supersedes: the schema-per-module part of [ADR-0005](0005-schema-per-module-and-uuidv7.md) (UUIDv7 stays).
- Amends: the note in [ADR-0035](0035-plural-table-names.md) on tables whose name a library fixes, now `event_publication` and `shedlock` in `public`.

## Context
ADR-0005 gave each module its own PostgreSQL schema, with no foreign keys or joins across modules, and Spring Modulith's module-aware Flyway added one history table per module with no guaranteed order between modules. The business domains (orders, reviews, shops, addresses) are tightly related, and every cross-module link had to be a plain `uuid` that nothing enforced. The user decided on 2026-12-07 to drop the schema split.

## Decision
- All tables live in the `public` schema. Flyway reads `db/migration` recursively into one `flyway_schema_history`, and Modulith's module-aware Flyway is off. The folders stay per module, and version order is global.
- Foreign keys across modules and read-only joins are allowed (persistence.md has the rules). Java module boundaries do not change: no cross-module entity, repository or JPA association.
- The existing migrations were edited in place to remove the schemas. None is deployed, so this is a one-time exception to "never edit a merged migration" (precedent: ADR-0035). It ends when the first shared environment exists. A local database is recreated with `docker compose down -v`.
- `addresses.user_id → users (id) ON DELETE CASCADE` is the one approved cross-module cascade (user decision, 2026-12-07). Any other needs its own approval.

## Rejected alternatives
- **Keep the schemas and add cross-schema foreign keys:** keeps four histories with no order between them.
- **A new migration that moves the tables:** nothing is deployed that needs one.

## Consequences
- persistence.md holds the table ownership map and the one-time exception.
- A completed event publication is deleted (ADR-0026), and no environment holds an outstanding one, so no event data migrates.
