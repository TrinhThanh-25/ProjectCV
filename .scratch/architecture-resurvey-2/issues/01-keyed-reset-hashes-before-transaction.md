# 01: A keyed Password reset hashes before its transaction

**What to build:** no behaviour change. With an `Idempotency-Key`, the Password reset submit hashes the new password before any transaction opens, then claims the key inside `PasswordResetTokenService.complete(token, hash, key)`, as `EmailChangeWriter.issue` does.

**Blocked by:** none

**Status:** ready-for-agent

Spec: [Architecture re-survey 2 fixes](../spec.md), stories 1–2, NFR 3.

Decisions: [decisions.md](../../architecture-review/decisions.md#re-survey-2-decided-2026-12-22) S2.

- [ ] Bug-fix loop: first add the keyed case to `VerificationResetTransactionIT` and watch it fail.
- [ ] `PasswordResetService.reset(token, newPassword, clientIp, key)` hashes, then calls the writer with the key; drop the method's Javadoc note about hashing inside the transaction.
- [ ] `PasswordResetTokenService.complete` takes an optional key and runs `idempotency.execute` inside its own `@Transactional`, scoped as today (`password-reset`, no User).
- [ ] `once()` stays for the reset request endpoint and `EmailVerificationService`.
- [ ] Close `20261222-1201-keyed-password-reset-hashes-inside-transaction` with an `## Update` section and the fix commit; regenerate the error-log index.
- [ ] `./mvnw verify` green.

**Contended writes:** Password reset submit.

## Requirements → tests

| Requirement | Test |
|---|---|
| Story 1: keyed reset unchanged | `VerificationResetIdempotencyIT`, `VerificationResetIdempotencyFailureIT` pass unchanged |
| Story 2 / NFR 3: hash outside the transaction | `VerificationResetTransactionIT`, new keyed case |
| Required test: contended write, Reset submit | `PasswordResetRaceIT`, `PasswordResetTokenRaceIT` pass unchanged |
