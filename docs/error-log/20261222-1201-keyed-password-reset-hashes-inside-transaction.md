# A keyed Password reset hashes the new password inside a transaction

- **Date/time found:** 2026-12-22 12:01 (+07:00)
- **Status:** open
- **Severity:** low
- **Module / feature:** identity / password reset
- **Found by:** improve-codebase-architecture re-survey on `docs/idempotency-rules`, confirmed by a second read of `PasswordResetService`
- **Fixed by:** none yet

## What
`PasswordResetService.reset(token, newPassword, clientIp, key)` with a key runs `once(...)`, which is `tx.executeWithoutResult(... idempotency.execute(..., work))`. The work calls `reset(token, newPassword, clientIp)`, which runs `tokens.complete(token, passwordEncoder.encode(newPassword))` (`PasswordResetService.java:90`). The password hash therefore runs inside the transaction and holds a pooled connection.

This breaks transactions.md, No slow work inside a transaction (no password hashing inside a transaction), and concurrency.md:41: an endpoint with slow work before its writer takes the key from its writer, so the slow work runs before the transaction opens. The method's own Javadoc states the deviation; no standard or ADR allows it.

## Root cause
Decision Q2 (2026-12-20) fixed the same defect for Email change start only (`20261219-2130-email-change-bcrypt-inside-idempotency-transaction`). The keyed Password reset, listed as #20 in `.scratch/transaction-locking-review/report.md`, was not part of that decision.

## Fix
Not fixed yet. Proposed: hash first, then take the key inside `PasswordResetTokenService.complete(token, hash, key)`, as `EmailChangeWriter.issue` does. A replay then costs one wasted hash.

## Lesson
When a decision fixes one instance of a standards breach, search for the other instances before closing it.
