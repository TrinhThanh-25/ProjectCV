# A full integration run again failed with "too many clients" and "Failed to obtain JDBC Connection"

- **Date/time found:** 2026-12-19 20:40 (+07:00)
- **Status:** resolved
- **Severity:** medium
- **Module / feature:** platform / test infrastructure
- **Found by:** failing tests in `.scratch/auth-concurrency-audit/verification-reset-report.md`: one `./mvnw verify` run of all `*IT` classes in a single JVM; about 55 tests failed in `ConfirmFailuresIT`, `UploadSlotIT`, `MediaApiIT` and others
- **Fixed by:** none yet (workaround: run the classes in separate Maven runs)

## What
A new Spring context failed with `FATAL: sorry, too many clients already`. At the same second the shared static Postgres container was stopped, so cached contexts got "Connection refused" and contexts that had to be built failed with "Failed to resolve parameter MockMvc". Every failing test passes alone. Same family as entry 0016.

## Root cause
Each cached context holds a Hikari pool of 4 and the context cache holds up to 32, so the server limit `max_connections` is passed. A failed context close also stops the shared container despite `destroyMethod = ""`.

## Fix
Not fixed. Proposed: raise `max_connections` in `PostgresTestcontainer`, or cap the context cache. Until then the report's 378 tests ran in separate Maven runs.

## Lesson
The single-JVM `verify` gate cannot go green until this is fixed; do not read its failures as test defects.

## Update 2026-12-20
Ticket 04 moved every `@MockitoSpyBean` fault seam onto the `@IntegrationTest` annotation, so all integration tests share one context instead of one per spy combination. A full `./mvnw verify` in a single JVM then passed (954 tests, 0 failures). Fixed by commit `test: declare every fault seam once on IntegrationTest`.
