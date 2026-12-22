# 01: A keyed Password reset hashes before its transaction

**What to build:** no behaviour change. With an `Idempotency-Key`, the Password reset submit hashes the new password before any transaction opens, then claims the key inside `PasswordResetTokenService.complete(token, hash, key)`, as `EmailChangeWriter.issue` does.

**Blocked by:** none

**Status:** ready-for-agent

Spec: [Identity credential refactor](../spec.md), stories 1–2, NFR 3.

Decisions: [decisions.md](../../architecture-review/decisions.md#re-survey-2-decided-2026-12-22) S2.

- [ ] Bug-fix loop: write `PasswordResetHashIT` first (keyed and unkeyed submit, `PasswordEncoder` spy records `TransactionSynchronizationManager.isActualTransactionActive()` during `encode`) and watch the keyed case fail.
- [ ] `PasswordResetService.reset(token, newPassword, clientIp, key)` hashes, then calls the writer with the key; drop its Javadoc note about hashing inside the transaction.
- [ ] `PasswordResetTokenService.complete` takes an optional key and runs `idempotency.execute` inside its own `@Transactional`, scope `password-reset` with no User, as today.
- [ ] `once()` stays for the reset request endpoint; `EmailVerificationService` is not touched.
- [ ] Close `20261222-1201-keyed-password-reset-hashes-inside-transaction` with an `## Update` section and the fix commit; regenerate the error-log index.
- [ ] `./mvnw verify` green.

**Contended writes:** Password reset submit (path unchanged).

## Requirements → tests

| Requirement | Test |
|---|---|
| Story 1: keyed reset unchanged | `VerificationResetIdempotencyIT`, `VerificationResetIdempotencyFailureIT`, `PasswordResetIT` pass unchanged |
| Story 2 / NFR 3: hash outside any transaction | new `PasswordResetHashIT` (keyed and unkeyed) |
| NFR 4 / Required test: contended write, Reset submit | `PasswordResetRaceIT`, `PasswordResetTokenRaceIT` pass unchanged |
