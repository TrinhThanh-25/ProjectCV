# 0025 — Password reset checks Suspension on the loaded User, not in its UPDATEs

- **Date/time found:** 2026-12-01 13:47 (+07:00)
- **Date/time resolved:** 2026-12-04 15:50 (+07:00)
- **Status:** resolved
- **Severity:** low
- **Module / feature:** user / password reset while suspended
- **Related issue / spec:** `.scratch/admin-user-management/issues/05-password-reset-while-suspended.md`
- **Related commits:**
  - Introduced by: `65c8954` feat(user): refuse Password reset for a suspended User
  - Fixed by: not committed yet (fix on feat/accounts-and-auth, 2026-12-04)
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

Reproduced before the fix by `SuspensionRaceIT` (`./mvnw -Dit.test=SuspensionRaceIT verify`), which holds one transaction open while the other side runs:

```text
[ERROR] Tests run: 4, Failures: 4, Errors: 0, Skipped: 0 -- in ...user.internal.service.SuspensionRaceIT
[ERROR] SuspensionRaceIT.resetWaitsForAnOpenSuspend  expected: 403 but was: 204
```

## Root cause
The Suspension rule was added as a read-then-write check; the existing UPDATEs were reused unchanged.

## Risks it brings
A suspended User's password is replaced by whoever held a Reset link at the moment of Suspension. They still cannot sign in while suspended, so impact is limited, but on Reinstatement the reset password is live — contradicting ticket 05's intent that the link is refused and stays unused. Likelihood low.

## How we solved it
The guard moved into the write. `updatePasswordHash` became `updatePasswordHashIfActive` (`... and u.status = ACTIVE`), and `PasswordResetTokenService.complete` throws `USER_ACCOUNT_SUSPENDED` when it updates zero rows. That UPDATE locks the row until commit, so `resetFailedLogins`, `markEmailVerified` and the grant after it cannot interleave with a suspend; a suspend that is still open makes the UPDATE wait and then re-check the status. The refusal rolls back, so the Reset link stays unused. The pre-check on the loaded User is gone: the UPDATE is now both the check and the guard. Guarded by `SuspensionRaceIT.resetWaitsForAnOpenSuspend`.

## Code before
```java
// file: src/main/java/com/trinhthanh/marketplace/user/internal/service/PasswordResetTokenService.java
if (users.findById(userId).orElseThrow().isSuspended()) { throw new DomainException(UserErrorCode.USER_ACCOUNT_SUSPENDED); }
users.updatePasswordHash(userId, newPasswordHash, now);
```

## Code after
// file: src/main/java/com/trinhthanh/marketplace/user/internal/service/PasswordResetTokenService.java
if (users.updatePasswordHashIfActive(userId, newPasswordHash, now) == 0) {
    throw new DomainException(UserErrorCode.USER_ACCOUNT_SUSPENDED);
}
users.resetFailedLogins(userId, now);
users.markEmailVerified(userId, now);

## Prevention / lessons
When a new condition gates an existing write, the write's WHERE clause changes too.

## Verification
`./mvnw -Dit.test=SuspensionRaceIT verify`: 4/4 failed before the fix, 4/4 pass after. `AdminSuspensionIT`, `AdminBootstrapServiceIT`, `PasswordResetSuspendedIT`, `PasswordResetIT`, `ChangePasswordIT`, `EmailVerificationIT` green (58 tests). Full gate: `./mvnw verify` BUILD SUCCESS (222 unit, 316 integration, 0 failures), run in a clean worktree of HEAD `10c276a` plus only this fix, because other sessions were writing to the shared `target/` at the time.
