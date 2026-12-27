# 04: User detail

**What to build:** An Admin reads one User's detail: the list row, plus the Suspension, any active Login lockout, and when the User was last active.

**Blocked by:** 03 (List and search Users)

**Status:** done

Spec: [Admin user management](../spec.md), story 24, decision 13.

- [x] `GET /api/v1/admin/users/{id}`, `ADMIN` only, returns the list row fields plus:
  - `suspendedAt` and `suspensionReason`, null while `ACTIVE`;
  - `loginLockedUntil`, null unless a Login lockout is active at the current time;
  - `lastActiveAt`, the latest `last_used_at` of the User's stored Sessions, or null.
- [x] An unknown ID is 404 `USER_NOT_FOUND`.
- [x] The committed OpenAPI spec is regenerated.
- [x] Tests:
  - an `ACTIVE` User with no lockout shows nulls;
  - a suspended User shows the time and reason, and after Reinstatement both are null again;
  - a locked User shows `loginLockedUntil`, and once the test clock moves past it, null;
  - `lastActiveAt` moves with a refresh;
  - an unknown ID gets 404, and non-Admin callers are refused.

## Requirements → tests

| Requirement | Test |
|---|---|
| Detail fields, Suspension, lockout, last active | `AdminUserDetailIT.activeUser`, `.suspensionShownThenCleared`, `.lockoutShownOnlyWhileActive`, `.lastActiveMovesWithRefresh`, `.noSessions` |
| Unknown ID 404; role checks | `AdminUserDetailIT.unknownId`, `.accessControl` |
| Required test: heavy read, N+1 guard (built from several tables) | none exists (standards review IMP-07) |

**Contended writes:** none. A read.
