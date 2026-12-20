# 05: Move audit-shaped tests to their modules; one replay test per endpoint

**What to build:** tests live in the package of what they test; the idempotency mechanism is tested once.

**Blocked by:** 03, 04

**Status:** ready-for-agent

Spec: [Architecture review refactor](../spec.md)

Decisions: [decisions.md](../decisions.md) Q7, Q12.

- [ ] Move `idempotencytarget/*IdempotencyTargetIT` into each module; drop `@Tag("idempotency-target")`, `Targets` and stale MISSING_* Javadoc.
- [ ] Split `IdentityRulesIT`, `CatalogRulesIT`, `AuditEventsAndRulesIT` by owning module; drop "Audit tests" headers.
- [ ] Per endpoint keep one replay test plus its own behaviour (fresh presigned URL, anonymous scope, stored wrong code); the PR lists each removed test and the `IdempotencyIT`/`IdempotencyRaceIT` test that covers it.
- [ ] Update the enforcement tag in concurrency.md, Idempotent requests, to the new class names.

**Contended writes:** none new.

## Requirements → tests

| Requirement | Test |
|---|---|
| Mechanism (claim, replay, mismatch, expiry, race) | `IdempotencyIT`, `IdempotencyRaceIT` |
| Each keyed endpoint replays | one `*IdempotencyIT.retryReplays` per module |
