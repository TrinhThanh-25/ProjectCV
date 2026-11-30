# Password login, Google sign-in and Reset link issue could outlive a concurrent Suspension

- **Date/time found:** 2026-12-05 09:50 (+07:00)
- **Date/time resolved:** 2026-12-05 10:10 (+07:00)
- **Status:** resolved
- **Severity:** medium
- **Module / feature:** user / login, google-sign-in, email-verification-and-reset
- **Related issue / spec:** `.scratch/standards-review/full-review-user-module.md` U1 and U7 (IMP-01, IMP-11); `.scratch/admin-user-management`
- **Related commits:**
  - Introduced by: `fc89c35` fix(user): lock the User so the Google takeover cannot be raced (the lock carries a password-hash condition, but no status condition); `f2e1bfc` feat(user): reset a password with a Reset link
  - Fixed by: `6b07a57` fix(user): guard sign-in and Reset link issue against a concurrent Suspension
- **Related branch / PR:** `claude/fix-user-module-review-262f09`

## What occurred
The standards review found that three write paths check "is the User suspended" on an entity loaded earlier, and the write that follows does not repeat the check:

- `AccountService.signIn` (password login) locked with `lockIfPasswordHashIs`, which has no `status` condition.
- `GoogleAccountService.signIn` (linked User) and `linkExisting` opened a Session after `ensureNotSuspended` on a loaded entity. `lockById` has no status condition either.
- `PasswordResetTokenService.issueFor` upserted a Reset link token and published the email event after the same kind of check.

A Suspension that commits between the check and the write has already run `revokeAll`, so the new Session survives it. The Session is refreshable again after Reinstatement. A Reset link and its email are issued for a suspended User.

Reproduced by four new tests in `SuspensionRaceIT`, each holding the suspend transaction open while the other side runs (the existing pattern in that class).

## Evidence
- **Failing test or command:** `./mvnw -Dit.test=SuspensionRaceIT verify`, run before the fix: 8 tests, 4 failures (the 4 new ones).
- **Request / response:** login, Google sign-in of a linked User and Google link of an existing User answered `200` instead of `403 USER_ACCOUNT_SUSPENDED`. The Reset link request left a token row behind.

```text
SuspensionRaceIT.googleLinkWaitsForAnOpenSuspend:301    expected: 403 but was: 200
SuspensionRaceIT.googleSignInWaitsForAnOpenSuspend:284  expected: 403 but was: 200
SuspensionRaceIT.loginWaitsForAnOpenSuspend:267         expected: 403 but was: 200
SuspensionRaceIT.resetRequestWaitsForAnOpenSuspend:324  expected: null but was: "94b94325f8df3343..."
```

## Root cause
The trigger is a Suspension committing in the window between the check and the write. The cause is the guard being in the entity check, not in the write: concurrency.md#conditional-updates says a check on an entity loaded earlier only picks the error response. The password-hash lock and `lockById` were written to stop a different race (the unverified Google takeover) and were never given the status condition.

## Risks it brings
A suspended User keeps a working Session, or can be mailed a Reset link, if the Suspension lands during a slow Argon2 check or a Google sign-in. Likelihood is low (a window of a few hundred milliseconds), but the impact is a Suspension that does not hold, and the Session returns to life on Reinstatement.

## How we solved it
`UserRepository.lockIfActive` and `lockIfActiveWithPasswordHash` lock the row only while `status = ACTIVE`. Postgres re-checks the condition after waiting for the Suspension's row lock, so a Suspension is never missed. `AccountService.signIn` uses the second (and answers `USER_ACCOUNT_SUSPENDED` when the User is suspended, `USER_INVALID_CREDENTIALS` otherwise), `GoogleAccountService` uses `AuthService.lockActive` in both paths, and `PasswordResetTokenService.issueFor` takes `lockIfActive` before the upsert and returns quietly when it is empty. One strategy for all three.

## Code before
```java
// AccountService.signIn
if (users.lockIfPasswordHashIs(userId.value(), checkedHash).isEmpty()) {
    throw AuthService.invalidCredentials();
}
// GoogleAccountService.signIn, linked path
AuthService.ensureNotSuspended(user);
return sessions.open(new UserId(user.getId()), user.roles(), userAgent);
// PasswordResetTokenService.issueFor
tokens.upsert(UuidV7.at(now), userId, hash, expiresAt, now);
```

## Code after
```java
// AccountService.signIn
if (users.lockIfActiveWithPasswordHash(userId.value(), checkedHash).isEmpty()) {
    throw users.existsByIdAndStatus(userId.value(), AccountStatus.SUSPENDED)
            ? new DomainException(UserErrorCode.USER_ACCOUNT_SUSPENDED)
            : AuthService.invalidCredentials();
}
// GoogleAccountService.signIn, linked path
AuthService.ensureNotSuspended(user);
AuthService.lockActive(users, user.getId());
// PasswordResetTokenService.issueFor
if (users.lockIfActive(userId).isEmpty()) {
    return;
}
tokens.upsert(UuidV7.at(now), userId, hash, expiresAt, now);
```

## Prevention / lessons
- A race test for every write that must not happen to a suspended User: `SuspensionRaceIT` now covers password login, both Google paths and the Reset link request, besides the earlier cases.
- The recurring pattern is "check on a loaded entity, then write". The review checklist question is "is `status = ACTIVE` in the lock or the `WHERE`?".

## Verification
`./mvnw -Dit.test=SuspensionRaceIT verify` green after the fix (8 of 8). Full `./mvnw verify` result is in the review report.
