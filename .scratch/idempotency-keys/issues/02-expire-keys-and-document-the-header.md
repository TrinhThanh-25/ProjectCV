# 02: Expire keys and document the header

**What to build:** a key older than 24 hours counts as new, so an old key reused much later does fresh work. An hourly job deletes expired keys so the table stays small. The OpenAPI spec shows `Idempotency-Key` as a required UUID header on every operation that takes it. Covers stories 11, 12 and 14 (P2).

**Blocked by:** 01 (the store, resolver and test endpoint)

**Status:** ready-for-agent

Spec: [Idempotency keys](../spec.md) (The algorithm step 3, Cleanup job, Module and interface)

- [ ] `IdempotencyApi` treats a matching row past `expires_at` as absent: it replaces the row and runs the work.
- [ ] An hourly `@Scheduled` job under ShedLock deletes rows past `expires_at` in one statement, reading the time from the injected `Clock`.
- [ ] The resolver documents the parameter for springdoc as a required header of format `uuid`.
- [ ] concurrency.md's cleanup rule moves up from Planned with its real tag.
- [ ] `./mvnw verify` is green.

**Contended writes:** none (the cleanup is one set-based delete under ShedLock, and an expired-key takeover is the key insert of 01)

| Requirement | Test |
|---|---|
| Story 11 / NFR 3 | `IdempotencyIT.expiredKeyRunsAgain` (test `Clock` advanced past 24 hours) |
| Story 12 / NFR 6 | `IdempotencyKeyCleanupIT.deletesOnlyExpiredKeys` |
| Story 14 | `IdempotencyIT.openApiShowsRequiredUuidHeader` (`/v3/api-docs` in the test context) |
