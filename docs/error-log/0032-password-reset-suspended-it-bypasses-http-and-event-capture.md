# 0032 — PasswordResetSuspendedIT arranges suspension through SQL and never captures the event of story 18

- **Date/time found:** 2026-12-01 17:52 (+07:00)
- **Date/time resolved:** 2026-12-04 15:50 (+07:00)
- **Status:** resolved
- **Severity:** low
- **Module / feature:** user / password reset while suspended (tests)
- **Related issue / spec:** `.scratch/admin-user-management/issues/05-password-reset-while-suspended.md, spec.md testing decisions`
- **Related commits:**
  - Introduced by: `65c8954` feat(user): refuse Password reset for a suspended User
  - Fixed by: not committed yet (fix on feat/accounts-and-auth, 2026-12-04)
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
`PasswordResetSuspendedIT` now suspends and reinstates through `POST /api/v1/admin/users/{id}/suspend|reinstate` with an Admin's token (new `suspend`, `reinstate` and `newAdmin` helpers), and records events with `@RecordApplicationEvents`. `requestSendsNothing` asserts that no `PasswordResetRequestedEvent` was published for the suspended User while one was for the active control User. `IdentityDb.suspend/reinstate` stay, because other tests (Google sign-in, the Bootstrap ITs) still use them to arrange state.

## Code before
```java
// file: src/test/java/com/trinhthanh/marketplace/user/internal/web/buyer/PasswordResetSuspendedIT.java
db.suspend(suspended);
```

## Code after
// file: src/test/java/com/trinhthanh/marketplace/user/internal/web/buyer/PasswordResetSuspendedIT.java
suspend(admin, suspended);   // POST /api/v1/admin/users/{id}/suspend
...
assertThat(events.stream(PasswordResetRequestedEvent.class))
        .noneMatch(e -> e.userId().value().toString().equals(db.userId(suspended)))
        .anyMatch(e -> e.userId().value().toString().equals(db.userId(control)));

## Prevention / lessons
Before adding a DB helper to arrange state, check the spec's testing decisions for whether HTTP is required.

## Verification
`./mvnw -Dit.test=AdminSuspensionIT,PasswordResetSuspendedIT verify`: 17 tests green. Full gate: `./mvnw verify` BUILD SUCCESS (222 unit, 316 integration, 0 failures), run in a clean worktree of HEAD `10c276a` plus only this fix, because other sessions were writing to the shared `target/` at the time.
