# 0024 — Suspend checks "not an Admin" on the loaded User, not in its UPDATE

- **Date/time found:** 2026-12-01 13:47 (+07:00)
- **Date/time resolved:** —
- **Status:** open
- **Severity:** medium
- **Module / feature:** user / admin user management (suspend)
- **Related issue / spec:** `.scratch/admin-user-management/issues/01-suspend-and-reinstate.md`, `.scratch/admin-user-management/issues/02-admins-from-configuration.md`
- **Related commits:**
  - Introduced by: `149c0be` feat(user): suspend and reinstate a User (the guard), made reachable by `5bfa8b7` feat(user): grant ADMIN to verified Users on the configured list (the parallel grant)
  - Fixed by: —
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

## Root cause
The trigger is a Bootstrap grant racing a suspend. The cause is that only one of the two conditions of the rule ("ACTIVE" and "not an Admin") was moved into the UPDATE; the other stayed on the loaded entity.

## Risks it brings
A suspended ADMIN: an Admin account that cannot sign in, and one that the spec says must never exist. Likelihood is low (needs a listed email verifying or resetting at the moment an Admin suspends it). Impact is moderate: an Admin is locked out and the invariant is broken in data.

## How we solved it
Not yet fixed. Proposed: add `and not exists (select r from ... where role = ADMIN)` to the suspend UPDATE (mapping a zero-row result to the right code by re-reading), or lock the User row (`SELECT ... FOR UPDATE`) before the role check and have the grant lock it too. Add a parallel test: suspend and grant at once never leave a suspended ADMIN; and two suspends give one 204 and one 409.

## Code before
```java
// file: src/main/java/com/trinhthanh/marketplace/user/internal/service/AdminUserService.java
if (user.roles().contains(Role.ADMIN)) { throw new DomainException(UserErrorCode.USER_ADMIN_NOT_SUSPENDABLE); }
if (users.suspend(target.value(), reason, now) == 0) { throw new DomainException(UserErrorCode.USER_ALREADY_SUSPENDED); }
```

## Code after
```java
// not fixed yet
```

## Prevention / lessons
Every condition of a guarded write goes in the WHERE clause, not only the status one. A rule that two writers can break needs a parallel test.

## Verification
Pending the fix.
