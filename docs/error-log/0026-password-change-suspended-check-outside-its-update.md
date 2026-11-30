# 0026 — Password change checks Suspension on the loaded User, not in its UPDATE

- **Date/time found:** 2026-12-01 13:47 (+07:00)
- **Date/time resolved:** 2026-12-04 15:50 (+07:00)
- **Status:** resolved
- **Severity:** low
- **Module / feature:** user / password change while suspended
- **Related issue / spec:** `.scratch/admin-user-management/issues/01-suspend-and-reinstate.md`
- **Related commits:**
  - Introduced by: `149c0be` feat(user): suspend and reinstate a User
  - Fixed by: not committed yet (fix on feat/accounts-and-auth, 2026-12-04)
- **Related branch / PR:** feat/accounts-and-auth

## What occurred
Found by the Standards axis of the `code-review` skill. No test fails. `PasswordService` calls `AuthService.ensureNotSuspended(user)` on the User it loaded, then `AccountService.changePassword` runs an unguarded `updatePasswordHash` and `resetFailedLogins`. A suspend committing in between is ignored.

```text
concurrency.md#conditional-updates / ADR-0029: a check on an entity loaded earlier is only a fast path.
```

## Evidence
- **Logs / Stack trace / Database state / files:** n/a (review finding).
- **Failing test or command:** none; no parallel test.
- **Request / response:** n/a

```text
// PasswordService.java:47-48 (HEAD 3e7753f)
AuthService.ensureNotSuspended(user);
accounts.changePassword(userId, passwordEncoder.encode(newPassword), current);
// AccountService.java:74
users.updatePasswordHash(userId.value(), newPasswordHash, clock.instant());
```

Reproduced before the fix by `SuspensionRaceIT` (`./mvnw -Dit.test=SuspensionRaceIT verify`), which holds one transaction open while the other side runs:

```text
[ERROR] Tests run: 4, Failures: 4, Errors: 0, Skipped: 0 -- in ...user.internal.service.SuspensionRaceIT
[ERROR] SuspensionRaceIT.changeWaitsForAnOpenSuspend  expected: 403 but was: 204
```

## Root cause
Same shape as [0025](0025-password-reset-suspended-check-outside-its-updates.md): a read-then-write check over an unguarded UPDATE.

## Risks it brings
A User being suspended can still change their password in the same instant (their Sessions are revoked by the suspend anyway). Low likelihood, low impact, but it breaks the documented rule and the pattern will be copied.

## How we solved it
`AccountService.changePassword` now uses the guarded `updatePasswordHashIfActive` and throws `USER_ACCOUNT_SUSPENDED` on zero rows; the transaction rolls back, so the failure count and the other Sessions are untouched. `PasswordService` keeps `ensureNotSuspended` as the fast path that picks the response before the password hash is computed. Guarded by `SuspensionRaceIT.changeWaitsForAnOpenSuspend`.

## Code before
```java
// file: src/main/java/com/trinhthanh/marketplace/user/internal/service/PasswordService.java
AuthService.ensureNotSuspended(user);
accounts.changePassword(userId, passwordEncoder.encode(newPassword), current);
```

## Code after
// file: src/main/java/com/trinhthanh/marketplace/user/internal/service/AccountService.java
if (users.updatePasswordHashIfActive(userId.value(), newPasswordHash, clock.instant()) == 0) {
    throw new DomainException(UserErrorCode.USER_ACCOUNT_SUSPENDED);
}

## Prevention / lessons
See 0024 and 0025.

## Verification
`./mvnw -Dit.test=SuspensionRaceIT verify`: 4/4 failed before the fix, 4/4 pass after. `AdminSuspensionIT`, `AdminBootstrapServiceIT`, `PasswordResetSuspendedIT`, `PasswordResetIT`, `ChangePasswordIT`, `EmailVerificationIT` green (58 tests). Full gate: `./mvnw verify` BUILD SUCCESS (222 unit, 316 integration, 0 failures), run in a clean worktree of HEAD `10c276a` plus only this fix, because other sessions were writing to the shared `target/` at the time.
