# 0032 — PasswordResetSuspendedIT arranges suspension through SQL and never captures the event of story 18

- **Date/time found:** 2026-12-01 17:52 (+07:00)
- **Date/time resolved:** —
- **Status:** open
- **Severity:** low
- **Module / feature:** user / password reset while suspended (tests)
- **Related issue / spec:** `.scratch/admin-user-management/issues/05-password-reset-while-suspended.md, spec.md testing decisions`
- **Related commits:**
  - Introduced by: `65c8954` feat(user): refuse Password reset for a suspended User
  - Fixed by: —
- **Related branch / PR:** feat/accounts-and-auth

## What occurred
The Spec review found two deviations from the spec's testing decisions. First, the test suspends and reinstates with `db.suspend` / `db.reinstate`, SQL helpers added to `IdentityDb`, although the Admin endpoints exist. Second, `requestSendsNothing` checks for no mail and a null token hash, but never asserts that no `PasswordResetRequestedEvent` was published. Found by the `code-review` skill's review of the admin-user-management commits (149c0be, 5bfa8b7, e15ecee, 802c073, 65c8954).

```text
spec.md: The database is read directly only to arrange state nothing outside can set up: making a User an Admin, and arranging Users for the list tests.
spec.md: Event capture with Modulith's published-events assertions, for stories 17 and 18.
```

## Evidence
- **Logs:** n/a (review finding).
- **Failing test or command:** none.
- **Stack trace:** n/a
- **Database state:** n/a
- **Request / response:** n/a
- **Screenshots / files:** n/a

```text
PasswordResetSuspendedIT.java:60  db.suspend(suspended);
:85 db.suspend(email);  :94 db.reinstate(email);  :106 db.suspend(email);  :110 db.reinstate(email);
No PublishedEvents / AssertablePublishedEvents in the class.
```

## Root cause
SQL helpers were quicker to write than signing in an Admin. The mailbox check was taken as enough proof of "nothing published".

## Risks it brings
Low. The suspend and reinstate flow the User actually goes through is not exercised end to end in these tests. A publish that the mail listener drops would go unnoticed.

## How we solved it
Not fixed yet. Proposed: suspend and reinstate through `POST /api/v1/admin/users/{id}/suspend|reinstate` with a bootstrapped Admin token; add `AssertablePublishedEvents` and assert that no `PasswordResetRequestedEvent` exists; remove the now-unused `IdentityDb.suspend/reinstate` helpers.

## Code before
```java
// file: src/test/java/com/trinhthanh/marketplace/user/internal/web/buyer/PasswordResetSuspendedIT.java
db.suspend(suspended);
```

## Code after
```java
// not fixed yet
```

## Prevention / lessons
Before adding a DB helper to arrange state, check the spec's testing decisions for whether HTTP is required.

## Verification
Pending the fix. Found by reading the code at HEAD `3e7753f`; no test fails today.
