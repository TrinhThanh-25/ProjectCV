# 20261205-1034 — The Reset link race test tripped the Login lockout

- **Date/time found:** 2026-12-05 10:34 (+07:00)
- **Date/time resolved:** 2026-12-05 10:50 (+07:00)
- **Status:** resolved
- **Severity:** low
- **Module / feature:** user / password reset (test only)
- **Related issue / spec:** `.scratch/email-verification-and-reset/issues/04-password-reset.md`
- **Related commits:**
  - Introduced by: not committed (found before the first commit)
  - Fixed by: the commit that adds `PasswordResetTokenRaceIT`
- **Related branch / PR:** `claude/fix-specs-tickets-review-6af547`

## What occurred
The new `PasswordResetTokenRaceIT` passed when run alone and failed in the full `./mvnw verify`. After 8 parallel submits of one Reset link, it tried to sign in with each of the 8 new passwords. Seven of them were wrong, so the account locked after the fifth failure.

```text
[ERROR] PasswordResetTokenRaceIT.oneTokenSwitchesThePasswordOnce
[login with new password 5]
expected: 401
 but was: 423
```

## Evidence
- **Failing test or command:** `./mvnw -o verify`, 325 tests, 1 failure, the one above.
- **Request / response:** `POST /api/v1/auth/login` returned 423 (`USER_LOGIN_LOCKED`) instead of 401.

## Root cause
The test, not the application. It asserted the losers' passwords with repeated wrong sign-ins against one account, which Login lockout (5 failures) is meant to refuse.

## Risks it brings
A flaky or order-dependent new test, and a false failure in the gate. No effect on the application.

## How we solved it
The test now signs in with the winner's password first (a success resets the count), then checks one losing password for 401.

## Code before
```java
for (int password = 0; password < SUBMITS; password++) {
    int expected = password == winners.get(0).password() ? 200 : 401;
    // ... login with every password
}
```

## Code after
```java
assertThat(loginStatus(email, passwordOf(winner))).isEqualTo(200);
assertThat(loginStatus(email, passwordOf(loser))).isEqualTo(401);
```

## Prevention / lessons
A test that checks many wrong passwords on one account must stay under the lockout threshold. Run a new IT in the full suite, not only alone.

## Verification
`./mvnw -Dit.test=PasswordResetTokenRaceIT verify` green. The full `./mvnw verify` is re-run after the fix.
