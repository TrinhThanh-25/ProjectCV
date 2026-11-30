# 0024 — Suspend checks "not an Admin" on the loaded User, not in its UPDATE

- **Date/time found:** 2026-12-01 13:47 (+07:00)
- **Date/time resolved:** 2026-12-04 15:50 (+07:00)
- **Status:** resolved
- **Severity:** medium
- **Module / feature:** user / admin user management (suspend)
- **Related issue / spec:** `.scratch/admin-user-management/issues/01-suspend-and-reinstate.md`, `.scratch/admin-user-management/issues/02-admins-from-configuration.md`
- **Related commits:**
  - Introduced by: `149c0be` feat(user): suspend and reinstate a User (the guard), made reachable by `5bfa8b7` feat(user): grant ADMIN to verified Users on the configured list (the parallel grant)
  - Fixed by: not committed yet (fix on feat/accounts-and-auth, 2026-12-04)
- **Related branch / PR:** feat/accounts-and-auth

## What occurred
Found by the Standards axis of the `code-review` skill on the admin-user-management commits. No test fails. `AdminUserService.suspend` refuses an Admin by reading the roles of the User it loaded earlier. The UPDATE that does the suspension only guards `status = ACTIVE`. A Bootstrap grant (`AdminBootstrapService.grantIfListed`, run from Email verification and Password reset) that commits between the check and the UPDATE produces a suspended ADMIN.

```text
concurrency.md#conditional-updates / ADR-0029: a write that is only allowed while a condition holds
carries that condition in its own WHERE clause, or locks the row first. A check on an entity loaded
earlier is only a fast path.
```

## Evidence
- **Logs:** n/a (review finding).
- **Failing test or command:** none. There is no parallel test of suspend against a grant, and none of two suspends at once, although the comment at `AdminUserService.java:50` claims one of two gets a 409.
- **Stack trace:** n/a
- **Database state:** n/a
- **Request / response:** n/a
- **Screenshots / files:** n/a

```text
// AdminUserService.java:44-53 (HEAD 3e7753f)
User user = users.findWithRolesById(target.value()).orElseThrow(AdminUserService::notFound);
if (user.roles().contains(Role.ADMIN)) { throw ...USER_ADMIN_NOT_SUSPENDABLE; }
if (users.suspend(target.value(), reason, now) == 0) { throw ...USER_ALREADY_SUSPENDED; }

// UserRepository.java:105
where u.id = :id and u.status = ...AccountStatus.ACTIVE
```

Reproduced before the fix by `SuspensionRaceIT` (`./mvnw -Dit.test=SuspensionRaceIT verify`), which holds one transaction open while the other side runs:

```text
[ERROR] Tests run: 4, Failures: 4, Errors: 0, Skipped: 0 -- in ...user.internal.service.SuspensionRaceIT
[ERROR] SuspensionRaceIT.suspendWaitsForAnOpenGrant  java.lang.AssertionError: Expected a DomainException, but the call succeeded
[ERROR] SuspensionRaceIT.grantWaitsForAnOpenSuspend  Expecting actual: ["ADMIN", "BUYER"] ... but some elements were not expected: ["ADMIN"]
```

## Root cause
The trigger is a Bootstrap grant racing a suspend. The cause is that only one of the two conditions of the rule ("ACTIVE" and "not an Admin") was moved into the UPDATE; the other stayed on the loaded entity.

## Risks it brings
A suspended ADMIN: an Admin account that cannot sign in, and one that the spec says must never exist. Likelihood is low (needs a listed email verifying or resetting at the moment an Admin suspends it). Impact is moderate: an Admin is locked out and the invariant is broken in data.

## How we solved it
Lock first, as concurrency.md#conditional-updates allows ("or locks the row first"); a `NOT EXISTS` in the UPDATE alone would not do, because under READ COMMITTED a grant can commit between the two and each side's statement still sees the other's old snapshot.

- `AdminUserService.suspend` locks the User row (`users.lockById`, `FOR NO KEY UPDATE`) before it loads the roles. The load is a new statement after the lock, so it sees a grant that committed while it waited.
- Both Bootstrap grant queries (`grantAdminToVerified`, `grantAdminToVerifiedUser`) select the User row `for share of u`. An open suspend makes the grant wait; when it commits, PostgreSQL re-checks `status = 'ACTIVE'` on the new row version and skips the User.

The lock is held only by an Admin's suspend, which is rare, so ADR-0029's concern about serialising logins does not apply. Guarded by `SuspensionRaceIT.suspendWaitsForAnOpenGrant` and `grantWaitsForAnOpenSuspend`, which force each order.

## Code before
```java
// file: src/main/java/com/trinhthanh/marketplace/user/internal/service/AdminUserService.java
if (user.roles().contains(Role.ADMIN)) { throw new DomainException(UserErrorCode.USER_ADMIN_NOT_SUSPENDABLE); }
if (users.suspend(target.value(), reason, now) == 0) { throw new DomainException(UserErrorCode.USER_ALREADY_SUSPENDED); }
```

## Code after
// file: src/main/java/com/trinhthanh/marketplace/user/internal/service/AdminUserService.java
if (users.lockById(target.value()).isEmpty()) {
    throw notFound();
}
User user = users.findWithRolesById(target.value()).orElseThrow(AdminUserService::notFound);
if (user.roles().contains(Role.ADMIN)) { throw new DomainException(UserErrorCode.USER_ADMIN_NOT_SUSPENDABLE); }

// file: src/main/java/com/trinhthanh/marketplace/user/internal/repository/UserRepository.java (both grants)
where u.id = :id and u.email in (:emails) and u.status = 'ACTIVE' and u.email_verified_at is not null
for share of u
on conflict do nothing

## Prevention / lessons
Every condition of a guarded write goes in the WHERE clause, not only the status one. A rule that two writers can break needs a parallel test.

## Verification
`./mvnw -Dit.test=SuspensionRaceIT verify`: 4/4 failed before the fix, 4/4 pass after. `AdminSuspensionIT`, `AdminBootstrapServiceIT`, `PasswordResetSuspendedIT`, `PasswordResetIT`, `ChangePasswordIT`, `EmailVerificationIT` green (58 tests). Full gate: `./mvnw verify` BUILD SUCCESS (222 unit, 316 integration, 0 failures), run in a clean worktree of HEAD `10c276a` plus only this fix, because other sessions were writing to the shared `target/` at the time.
