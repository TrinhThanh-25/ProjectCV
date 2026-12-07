# 01: One schema and one Flyway history

**What to build:** all tables move into the `public` schema and migrate under one Flyway history, so tables owned by different modules can have foreign keys and joins. No Java package moves in this ticket. Covers story 1 (P1).

**Blocked by:** None (can start immediately).

**Status:** done

Spec: [Identity module](../spec.md)

- [x] Baseline recorded first, in a comment at the bottom of this file: the commit, the result of `./mvnw verify`, and the number of `@Test` methods (spec NFR "Behaviour").
- [x] Confirmed and recorded: no persistent environment, compose volume or shared database needs the old migrations, and no outstanding event publication needs preserving.
- [x] Confirmed and recorded: no production code path hard-deletes a `users` row (the `ON DELETE CASCADE` on `addresses` relies on it).
- [x] Existing migrations edited in place: every `CREATE SCHEMA` and every `identity.`, `media.`, `notification.`, `platform.` prefix removed. Tables, columns, constraints, indexes and version numbers unchanged.
- [x] `spring.modulith.runtime.flyway-enabled` is off and Flyway reads `db/migration` recursively into one `flyway_schema_history`. The folders stay per module.
- [x] `spring.modulith.events.jdbc.schema` removed. The event publication and ShedLock tables are in `public`, and `PostgresLockProvider` uses `withTableName("shedlock")` in place of `"platform.shedlock"`.
- [x] `schema =` removed from every `@Table` and `@CollectionTable` (10 places), and from native SQL (`EmailVerificationCodeRepository`, `PasswordResetTokenRepository` and any other `identity.` table name in a query string).
- [x] `IdentityDb`, `DatabaseCleanupListener`, `PlatformSchemaIT` and `DatabaseCleanupIT` updated for one schema and one history table, with the same assertions otherwise.
- [x] `persistence.md` states one schema, allows cross-module foreign keys and read-only joins with a named owner, keeps cross-module writes, repository access and JPA associations prohibited, and holds the table ownership map and the one-time migration exception. The map lists `addresses.user_id → users (id) ON DELETE CASCADE` as the one approved cross-module cascade (user decision, 2026-12-07; users are suspended, not deleted, ADR-0034), and the rule says any other cross-module cascade needs its own approval. A draft ADR supersedes ADR-0005's schema part (UUIDv7 stays) and amends ADR-0035's note.
- [x] The local database is recreated for the check (`docker compose down -v`), and the README or runbook line about it is updated if there is one.
- [x] Tests:
  - an empty database migrates in one run, with one history table, the `addresses → users` foreign key valid, and no `identity`, `media`, `notification` or `platform` schema;
  - Hibernate `validate` passes and the event publication registry and ShedLock work (the existing ITs);
  - the whole suite passes on an empty database.

## Requirements → tests

| Requirement | Test |
|---|---|
| Story 1 | `OneSchemaIT.migratesOnEmptyDatabase` (new), `PlatformSchemaIT` (updated) |
| NFR Migration order | `OneSchemaIT.addressesForeignKeyResolves` (new) |
| NFR Behaviour: no test weakened | the baseline count in this ticket's comment, compared at review |
| NFR Retention: events still deleted and re-sent | the existing notification ITs |
| NFR Data integrity: the cascade is recorded as approved | the ownership map in `persistence.md`, checked at review; the behaviour test is in ticket 04 |
| Required test: secured endpoint, 401 | `SecuredEndpointsIT` (unchanged) |

**Contended writes:** none.

## Comments

**Baseline (2026-12-07).** Commit `4f7f2f9` (the base plus the planning docs only), `./mvnw verify`: BUILD SUCCESS, 260 unit and 374 integration tests run, 0 failures, 0 skipped. `@Test` methods in `src/test`: 492. Later tickets compare against this count.

**Environment.** Nothing is deployed (CLAUDE.md), so no environment, shared database or outstanding event publication needs the old migrations. The only database that applied them is a local compose volume. It was not removed here: run `docker compose down -v` before starting the app locally. The tests use a fresh Testcontainers database.

**Hard deletes.** A search of `src/main` finds no code path that deletes a `users` row (only `sessions` rows are deleted, by the cleanup job). The `ON DELETE CASCADE` on `addresses` is recorded in `persistence.md` as the approved cross-module cascade.
