# 04: User detail

**What to build:** An Admin reads one User's detail: the list row, plus the Suspension, any active Login lockout, and when the User was last active.

**Blocked by:** 03 (List and search Users)

**Status:** ready-for-agent

Spec: [Admin user management](../spec.md), story 24, decision 13.

- [ ] `GET /api/v1/admin/users/{id}`, `ADMIN` only, returns the list row fields plus:
  - `suspendedAt` and `suspensionReason`, null while `ACTIVE`;
  - `loginLockedUntil`, null unless a Login lockout is active at the current time;
  - `lastActiveAt`, the latest `last_used_at` of the User's stored Sessions, or null.
- [ ] An unknown ID is 404 `USER_NOT_FOUND`.
- [ ] The committed OpenAPI spec is regenerated.
- [ ] Tests:
  - an `ACTIVE` User with no lockout shows nulls;
  - a suspended User shows the time and reason, and after Reinstatement both are null again;
  - a locked User shows `loginLockedUntil`, and once the test clock moves past it, null;
  - `lastActiveAt` moves with a refresh;
  - an unknown ID gets 404, and non-Admin callers are refused.
