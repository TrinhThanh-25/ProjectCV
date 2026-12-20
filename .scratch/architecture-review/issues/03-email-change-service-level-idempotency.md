# 03: Email change takes its idempotency key in the writer

**What to build:** `POST /api/v1/me/email-change` stops using `@Idempotent`; `EmailChangeWriter` calls `IdempotencyApi.execute` inside its own transaction, so the BCrypt check runs before any transaction opens.

**Blocked by:** 02

**Status:** ready-for-agent

Spec: [Architecture review refactor](../spec.md)

Decisions: [decisions.md](../decisions.md) Q2, [ADR draft](../../../docs/adr/draft-two-idempotency-paths-split-by-slow-work.md).

- [ ] Remove `@Idempotent` from the Email change start (and prove, if it does slow work) in `EmailChangeController`.
- [ ] The writer claims the key with the business write, like `EmailVerificationService`. The three private `once(...)` helpers MAY collapse into one shared helper if this ticket adds a fourth copy.
- [ ] Replay answers the first outcome; a wrong password is not stored (non-2xx rolls back).
- [ ] Update error-log entry `20261219-2130-…` to resolved; regenerate the OpenAPI spec if the contract changed.

**Contended writes:** Email change start with the same key in parallel.

## Requirements → tests

| Requirement | Test |
|---|---|
| No transaction open during BCrypt | new `EmailChangeIdempotencyIT.passwordCheckRunsOutsideTransaction` (via `PasswordCheckGate`, asserts no User-row lock held) |
| Replay with same key | `EmailChangeIdempotencyIT.retryReplays` |
| Required test: contended write | `EmailChangeIdempotencyIT.parallelSameKeyIssuesOnce` |
