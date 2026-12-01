# 0025 — Password reset checks Suspension on the loaded User, not in its UPDATEs

- **Date/time found:** 2026-12-01 13:47 (+07:00)
- **Date/time resolved:** —
- **Status:** open
- **Severity:** low
- **Module / feature:** user / password reset while suspended
- **Related issue / spec:** `.scratch/admin-user-management/issues/05-password-reset-while-suspended.md`
- **Related commits:**
  - Introduced by: `65c8954` feat(user): refuse Password reset for a suspended User
  - Fixed by: —
- **Related branch / PR:** feat/accounts-and-auth

## What occurred
Found by the Standards axis of the `code-review` skill. No test fails. `PasswordResetTokenService.complete` reads the User with `findById` and refuses if suspended. Then `updatePasswordHash`, `resetFailedLogins` and `markEmailVerified` run with no status guard. A suspend that commits after the read lets the reset change a suspended User's password, clear their lockout and verify their email.

```text
concurrency.md#conditional-updates / ADR-0029: a check on an entity loaded earlier is only a fast path.
```

## Evidence
- **Logs:** n/a (review finding).
- **Failing test or command:** none; no parallel test of reset against suspend.
- **Stack trace / Database state / Request / response / files:** n/a

```text
// PasswordResetTokenService.java:89-94 (HEAD 3e7753f)
if (users.findById(userId).orElseThrow().isSuspended()) { throw ...USER_ACCOUNT_SUSPENDED; }
users.updatePasswordHash(userId, newPasswordHash, now);   // where u.id = :id
users.resetFailedLogins(userId, now);
users.markEmailVerified(userId, now);
```

## Root cause
The Suspension rule was added as a read-then-write check; the existing UPDATEs were reused unchanged.

## Risks it brings
A suspended User's password is replaced by whoever held a Reset link at the moment of Suspension. They still cannot sign in while suspended, so impact is limited, but on Reinstatement the reset password is live — contradicting ticket 05's intent that the link is refused and stays unused. Likelihood low.

## How we solved it
Not yet fixed. Proposed: a status-guarded `updatePasswordHashIfActive` (`... and u.status = ACTIVE`) whose zero-row result throws `USER_ACCOUNT_SUSPENDED` (rolling back the consumed token), or lock the User row before the check.

## Code before
```java
// file: src/main/java/com/trinhthanh/marketplace/user/internal/service/PasswordResetTokenService.java
if (users.findById(userId).orElseThrow().isSuspended()) { throw new DomainException(UserErrorCode.USER_ACCOUNT_SUSPENDED); }
users.updatePasswordHash(userId, newPasswordHash, now);
```

## Code after
```java
// not fixed yet
```

## Prevention / lessons
When a new condition gates an existing write, the write's WHERE clause changes too.

## Verification
Pending the fix.
