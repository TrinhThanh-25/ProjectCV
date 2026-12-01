# 0026 — Password change checks Suspension on the loaded User, not in its UPDATE

- **Date/time found:** 2026-12-01 13:47 (+07:00)
- **Date/time resolved:** —
- **Status:** open
- **Severity:** low
- **Module / feature:** user / password change while suspended
- **Related issue / spec:** `.scratch/admin-user-management/issues/01-suspend-and-reinstate.md`
- **Related commits:**
  - Introduced by: `149c0be` feat(user): suspend and reinstate a User
  - Fixed by: —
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

## Root cause
Same shape as [0025](0025-password-reset-suspended-check-outside-its-updates.md): a read-then-write check over an unguarded UPDATE.

## Risks it brings
A User being suspended can still change their password in the same instant (their Sessions are revoked by the suspend anyway). Low likelihood, low impact, but it breaks the documented rule and the pattern will be copied.

## How we solved it
Not yet fixed. Proposed: share the status-guarded password UPDATE proposed in 0025 and map zero rows to `USER_ACCOUNT_SUSPENDED`.

## Code before
```java
// file: src/main/java/com/trinhthanh/marketplace/user/internal/service/PasswordService.java
AuthService.ensureNotSuspended(user);
accounts.changePassword(userId, passwordEncoder.encode(newPassword), current);
```

## Code after
```java
// not fixed yet
```

## Prevention / lessons
See 0024 and 0025.

## Verification
Pending the fix.
