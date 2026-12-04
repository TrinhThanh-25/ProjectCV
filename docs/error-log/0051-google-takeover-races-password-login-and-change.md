# 0051 — The unverified Google takeover can be raced by the first registrant's login or password change

- **Date/time found:** 2026-12-01 13:45 (+07:00)
- **Date/time resolved:** 2026-12-04 15:30 (+07:00)
- **Status:** resolved
- **Severity:** high
- **Module / feature:** user / Google sign-in (unverified takeover)
- **Related issue / spec:** `.scratch/google-sign-in/issues/02-link-existing-user.md` (story 17)
- **Related commits:**
  - Introduced by: `a1d5f5e` feat(user): link a Google sign-in to the User with the same email
  - Fixed by: `fc89c35` fix(user): lock the User so the Google takeover cannot be raced
- **Related branch / PR:** `feat/accounts-and-auth`

## What occurred
Found in a code review of the Google sign-in feature (both the Standards and the Spec axes reported it). When a Google sign-in matches an unverified User's email, the takeover removes that User's password, clears the lockout, marks the email verified and revokes every Session. Story 17 says this has to shut the first registrant out completely. It did not, in three ways:

1. **Password login.** `AuthService.login` reads the password hash and runs BCrypt outside any transaction, then `AccountService.signIn` opens a Session. If the takeover commits between the two, the new Session is not one `revokeAll` saw, so the first registrant stays signed in.
2. **Password change.** `PasswordService.change` checks the current password against the loaded hash, then `AccountService.changePassword` writes the new hash with no guard. If the takeover commits in between, the first registrant gets a password back on the taken-over account.
3. **Email verification.** The takeover decided "unverified" from the `User` loaded earlier, then ran `clearPasswordHash` with no guard and ignored the row count of `markEmailVerified`. An Email verification that committed in between still lost its password and Sessions.

Reproduce with `GoogleTakeoverRaceIT`: it registers an unverified User, then releases a burst of password logins (or password changes) together with one Google sign-in.

```text
[round 0: a password Session outlived the takeover]
expected: 401
 but was: 200
	at ...GoogleTakeoverRaceIT.loginsRacingTheTakeoverKeepNoSession(GoogleTakeoverRaceIT.java:114)

[round 0: a password set by a change outlived the takeover]
expected: 401
 but was: 200
	at ...GoogleTakeoverRaceIT.changesRacingTheTakeoverSetNoPassword(GoogleTakeoverRaceIT.java:174)
```

## Evidence
- **Logs:** n/a
- **Failing test or command:** `./mvnw -Dit.test=GoogleTakeoverRaceIT verify` before the fix. Both tests failed in round 0 of 10, in a clean worktree at `f5f5244`.
- **Stack trace:** see above
- **Database state:** n/a. A refresh with the surviving Session's token answered 200, and a login with the changed password answered 200.
- **Request / response:** `POST /api/v1/auth/refresh` → 200 (expected 401); `POST /api/v1/auth/login` → 200 (expected 401)
- **Screenshots / files:** n/a

```text
Tests run: 2, Failures: 2, Errors: 0, Skipped: 0, Time elapsed: 15.89 s <<< FAILURE! -- in ...GoogleTakeoverRaceIT
```

## Root cause
The takeover ran in one transaction but locked nothing that the first registrant's requests also locked. Login and password change check the password outside a transaction, because BCrypt is slow. Their later writes trusted that check without asking whether the hash was still the same. The takeover itself trusted an entity it had loaded earlier, against concurrency.md#conditional-updates and ADR-0029: "a check on an entity loaded earlier is only a fast path" and "the UPDATE's row count decides".

## Risks it brings
This is a pre-account-takeover hole, exactly the case story 17 is meant to close. Someone who registered a victim's email first and kept logging in or changing the password could keep access after the real owner signed in with Google. The window is the length of a BCrypt check, so it is not narrow. Likelihood is low, because the attack needs timing and an unverified account, but the impact is high: account takeover.

## How we solved it
- `UserRepository.lockIfPasswordHashIs(id, hash)` is a `SELECT … FOR UPDATE` that matches only while the hash is still the one checked. Postgres re-checks the condition after waiting for a concurrent writer, so it sees a takeover's commit.
- `AccountService.signIn` and `AccountService.changePassword` now take the checked hash and lock with it first. Login answers `USER_INVALID_CREDENTIALS` if the hash has changed. Change password answers `USER_CURRENT_PASSWORD_INCORRECT` and writes nothing.
- The takeover now calls `lockById` first. `markEmailVerified`'s row count decides whether to clear the password, reset the lockout and revoke Sessions. A User verified in the meantime is simply linked.
- Rejected: guarding only `clearPasswordHash` with `emailVerifiedAt is null`. That fixes case 3 but not cases 1 and 2, which need the readers to take the same lock.
- Guarded by `GoogleTakeoverRaceIT`, which runs 10 rounds of 6 parallel logins or changes plus one Google sign-in, and by the existing `GoogleLinkExistingUserIT` tests. Case 3 (verification racing the takeover) has no deterministic test: the window is inside one request, with no BCrypt to widen it. It is covered by the lock and the row-count decision.

## Code before
```java
// file: src/main/java/com/trinhthanh/marketplace/user/internal/service/GoogleAccountService.java
if (!user.isEmailVerified()) {
    Instant now = clock.instant();
    users.clearPasswordHash(id, now);
    users.resetFailedLogins(id, now);
    users.markEmailVerified(id, now);
    sessions.revokeAll(userId);
}

// file: src/main/java/com/trinhthanh/marketplace/user/internal/service/AccountService.java
public IssuedTokens signIn(UserId userId, Set<Role> roles, @Nullable String userAgent) {
    users.resetFailedLogins(userId.value(), clock.instant());
    return sessions.open(userId, roles, userAgent);
}
public void changePassword(UserId userId, String newPasswordHash, SessionId keep) {
    users.updatePasswordHash(userId.value(), newPasswordHash, clock.instant());
    ...
}
```

## Code after
```java
// file: src/main/java/com/trinhthanh/marketplace/user/internal/service/GoogleAccountService.java
users.lockById(id);
Instant now = clock.instant();
if (users.markEmailVerified(id, now) == 1) {
    users.clearPasswordHash(id, now);
    users.resetFailedLogins(id, now);
    sessions.revokeAll(userId);
}

// file: src/main/java/com/trinhthanh/marketplace/user/internal/service/AccountService.java
public IssuedTokens signIn(UserId userId, String checkedHash, Set<Role> roles, @Nullable String userAgent) {
    if (users.lockIfPasswordHashIs(userId.value(), checkedHash).isEmpty()) {
        throw AuthService.invalidCredentials();
    }
    ...
}
public void changePassword(UserId userId, String checkedHash, String newPasswordHash, SessionId keep) {
    if (users.lockIfPasswordHashIs(userId.value(), checkedHash).isEmpty()) {
        throw new DomainException(UserErrorCode.USER_CURRENT_PASSWORD_INCORRECT);
    }
    ...
}
```

## Prevention / lessons
A write that acts on a check made outside its transaction, such as a password checked before a slow hash, has to re-assert that check under a lock or in its `WHERE` clause. When a feature revokes or removes something (Sessions, a password), its concurrency test should race it against every request that can create that thing, not only against itself. No standard changed: concurrency.md#conditional-updates already covers this.

## Verification
- `./mvnw -Dit.test=GoogleTakeoverRaceIT verify`: red before the fix, green after.
- `GoogleLinkExistingUserIT`, `GooglePasswordlessUserIT`, `ChangePasswordIT`, `LoginLockoutIT`, `LoginAttemptServiceIT`, `PasswordReset*IT` and `EmailVerificationIT` are green.
- `./mvnw verify` in a clean worktree at `f5f5244` plus the fix: 308 tests, 0 failures, BUILD SUCCESS (2026-12-04).
