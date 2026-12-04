# 0033 — AdminSuspensionIT proves revocation by reading `revoked_at` and never checks that reinstating leaves the lockout alone

- **Date/time found:** 2026-12-01 17:52 (+07:00)
- **Date/time resolved:** 2026-12-04 15:50 (+07:00)
- **Status:** resolved
- **Severity:** low
- **Module / feature:** user / suspend and reinstate (tests)
- **Related issue / spec:** `.scratch/admin-user-management/issues/01-suspend-and-reinstate.md, spec.md testing decisions`
- **Related commits:**
  - Introduced by: `149c0be` feat(user): suspend and reinstate a User
  - Fixed by: not committed yet (fix on feat/accounts-and-auth, 2026-12-04)
- **Related branch / PR:** feat/accounts-and-auth

## What occurred
The Spec review found two gaps. First, the refusals and race tests assert on `db.sessionRevokedAt`, and the refusals test proves "nothing changes" for an Admin target only through the DB. Second, ticket 01 says "Sessions and the Login lockout are untouched" on reinstate, but `reinstateRestoresLogin` checks Sessions only. Found by the `code-review` skill's review of the admin-user-management commits (149c0be, 5bfa8b7, e15ecee, 802c073, 65c8954).

```text
spec.md: Suspension revoking Sessions is proven by a refresh failing, not by reading revoked_at.
ticket 01: Sessions and the Login lockout are untouched.
```

## Evidence
- **Logs:** n/a (review finding).
- **Failing test or command:** none.
- **Stack trace:** n/a
- **Database state:** n/a
- **Request / response:** n/a
- **Screenshots / files:** n/a

```text
AdminSuspensionIT.java:200  .allSatisfy(s -> assertThat(db.sessionRevokedAt(s)).isNull());
AdminSuspensionIT.java:320  .allSatisfy(s -> assertThat(db.sessionRevokedAt(s)).isNotNull());
AdminSuspensionIT.java:151  void reinstateRestoresLogin() — no lockout assertion.
```

## Root cause
The DB helper was a quick way to assert both outcomes. The lockout half of the acceptance criterion was missed.

## Risks it brings
Low. The production code is correct (`UserRepository.reinstate` does not touch `locked_until`). But a regression that cleared or set the lockout on reinstate would pass, and the tests are coupled to the schema.

## How we solved it
In `AdminSuspensionIT`, `refusals` now proves that "nothing changes" for the Admin target by refreshing that Admin's token (200), not by reading `revoked_at`; `suspendRacesRefresh` drops its extra `revoked_at` assertion and keeps the refresh checks. A new test, `reinstateKeepsTheLockout`, suspends a User, locks them out with five wrong passwords, reinstates them, and asserts that the right password is still refused with 423 `USER_LOGIN_LOCKED`.

## Code before
```java
// file: src/test/java/com/trinhthanh/marketplace/user/internal/web/admin/AdminSuspensionIT.java
assertThat(db.sessionRevokedAt(s)).isNull();
```

## Code after
// file: src/test/java/com/trinhthanh/marketplace/user/internal/web/admin/AdminSuspensionIT.java
assertThat(refreshStatus(otherAdmin)).isEqualTo(200);
...
mvc.perform(reinstate(admin, db.userId(email))).andExpect(status().isNoContent());
mvc.perform(AuthSupport.loginRequest(email, AuthSupport.PASSWORD, true))
        .andExpect(status().is(423))
        .andExpect(jsonPath("$.code").value("USER_LOGIN_LOCKED"));

## Prevention / lessons
Map each acceptance-criteria clause to an assertion when writing the IT, and follow the spec's "proven by" testing decisions literally.

## Verification
`./mvnw -Dit.test=AdminSuspensionIT,PasswordResetSuspendedIT verify`: 17 tests green. Full gate: `./mvnw verify` BUILD SUCCESS (222 unit, 316 integration, 0 failures), run in a clean worktree of HEAD `10c276a` plus only this fix, because other sessions were writing to the shared `target/` at the time.
