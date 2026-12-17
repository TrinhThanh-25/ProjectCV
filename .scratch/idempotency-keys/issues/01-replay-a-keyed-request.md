# 01: Replay a keyed request once per User

**What to build:** a module makes an endpoint idempotent with one `platform` call inside its service transaction and one controller parameter. A client that sends an `Idempotency-Key` gets the first result back on every retry with the same request, even from a new Session or in a double tap, with no second effect. The same key with a different request is refused, a failed request leaves no key, a missing or malformed key is a 400, and keys never cross Users. Proven through a test-only endpoint. Covers stories 1–10 and 13 (P1).

**Blocked by:** None (can start immediately)

**Status:** ready-for-agent

Spec: [Idempotency keys](../spec.md) (Module and interface, The algorithm, Request hash, Schema)

- [ ] A `platform` migration creates `idempotency_keys` (`user_id`, `key`, `request_hash`, `response` jsonb, `expires_at`, `created_at`), primary key `(user_id, key)`, index on `expires_at`. No `version`, `created_by` or `updated_by`, and persistence.md states the exception for it.
- [ ] `IdempotencyApi` joins the caller's transaction and fails without one. It inserts the key ignoring a conflict, runs the work and stores its JSON result on a fresh insert, replays the stored result on a match, and throws `IDEMPOTENCY_KEY_PAYLOAD_MISMATCH` (422) on a different `request_hash`. `expires_at` is 24 hours after the time from the injected `Clock`.
- [ ] A `platform` argument resolver supplies the idempotent request (key and hash) to a controller parameter. A missing or non-UUID header answers 400 `VALIDATION_FAILED` with an `errors[]` entry for `Idempotency-Key`, through the Problem Details advice.
- [ ] A `platform` filter caches the raw body only for requests carrying `Idempotency-Key`. The hash is SHA-256 over method, path and raw body bytes.
- [ ] Replays and refusals are logged at DEBUG with the key and User ID only. Body and stored response are never logged.
- [ ] Test sources hold the test-only controller and service (two paths, one body value rejected with a domain error, one row per success in a test-only table), in a nested test configuration imported only by the idempotency test classes.
- [ ] Documents moved up from Planned with real tags: concurrency.md store rules (the lease rule, the 409 row and the cleanup job stay Planned), api.md `Idempotency-Key` header rule. architecture.md's `platform` row drops "(planned)" for the store. The roadmap's COD checkout step no longer builds the store.
- [ ] `./mvnw verify` is green, and the committed OpenAPI spec is unchanged (the test endpoint is not in the shared context).

**Contended writes:** the key insert (one effect per `(user_id, key)`)

| Requirement | Test |
|---|---|
| Stories 1, 2 | `IdempotencyIT.retryReplaysStatusAndBody` (one test-table row) |
| Story 3 / NFR 4 / Required test: contended write path | `IdempotencyRaceIT.parallelRequestsWithOneKeyCreateOneResult` (10 threads, `RaceSupport.raceAll`) |
| Story 4 | `IdempotencyIT.retryFromNewSessionReplays` |
| Story 5 | `IdempotencyIT.failedRequestLeavesNoKey` |
| Story 6 | `IdempotencyIT.sameKeyDifferentBodyIs422` |
| Story 7 | `IdempotencyIT.sameKeyOtherPathIs422` |
| Stories 8, 9 | `IdempotencyIT.missingKeyIs400`, `IdempotencyIT.malformedKeyIs400` (no key row) |
| Story 10 / NFR 2 | `IdempotencyIT.keysAreSeparatePerUser` |
| Story 13 | covered by the rows above: the test endpoint uses only `IdempotencyApi` and the resolver |
| NFR 1: no secret stored | review (credential-endpoint rule in concurrency.md) |
| NFR 7: logging | review |
| Table ownership | `TableOwnershipTest` |
| Module boundary | `ModularityTest` |
| Required test: secured endpoint, 401 | none: no production endpoint is added |
