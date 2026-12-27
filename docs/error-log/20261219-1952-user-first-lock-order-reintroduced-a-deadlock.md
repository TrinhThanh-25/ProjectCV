# Reversing the lock order to User-first reintroduced a known deadlock and hung the test run

- **Date/time found:** 2026-12-19 19:52 (+07:00)
- **Date/time resolved:** 2026-12-19 19:52 (+07:00)
- **Status:** resolved
- **Severity:** medium
- **Module / feature:** identity / locking order
- **Related issue / spec:** `.scratch/transaction-locking-review/report.md`, section 5
- **Related commits:**
  - Introduced by: `uncommitted` (first version of the locking change in this session)
  - Fixed by: `uncommitted`
- **Related branch / PR:** `docs/idempotency-rules`

## What occurred
The locking review proposed "lock the User row first" as the one rule. The first implementation followed it: Reset submit, Verification check, Email change start and Google takeover took the User row before their credential row. The run of the identity integration tests then hung for 12 minutes, and several tests that had passed failed.

```text
pid 83 idle in transaction  select 1 from refresh_tokens where session_id = $1::uuid for update   (held by the test)
pid 81 active, wait Lock    delete from refresh_tokens rt1_0 where rt1_0.session_id=$1 and rt1_0.used_at is null
pid 82 active, wait Lock    update sessions s1_0 set revoked_at=$1 ... where s1_0.id=$3 ...
```

## Evidence
- **Failing test or command:** `SellerRegistrationTokenRaceIT.registrationRacingLogoutLeavesNoUsableToken` hung. Later run: `PasswordChangeResetRaceIT.changeRacingAResetSubmitHasOneWinner`, `PasswordResetRaceIT` (3 tests), `VerificationResetTransactionIT.registrationFailingOnTheCodeLeavesNothing`, `PasswordResetVerificationRaceIT.wrongAttemptRacingAResetKeepsTheVerifiedState` failed.
- **Database state:** `pg_stat_activity` as above.

## Root cause
Trigger: a Session-row lock in `reissue` (the test parks the registration there and calls logout from its own thread, which then waits on the lock). Underlying cause: the review's order was wrong for identity. A proof or resend writes its code row and then needs the User row, and a Reset submit consumes the token and then needs the User, so the working order is credential rows first, User last. User-first would also have reintroduced the deadlock of `20261213-1019-suspension-and-reset-deadlock-with-email-change-proof.md` (Reset: User then code row; proof: code row then User). The review did not trace every path that takes both rows.

## Risks it brings
Deadlocks between a Reset submit and an Email change proof in production (one request killed with a 500), and tests that wait forever.

## How we solved it
Stopped the run, restored credential rows first and the User row last everywhere (`issueFor` writes its token first, `changePassword` deletes the token first, `issue`/`request` write the code row first, the Google takeover locks token and Pending email rows first). Dropped the Session lock and fixed G18 in `rotate` instead. Rejected: rewriting the tests to park differently, which would have changed what they prove.

## Code before
```java
// PasswordResetTokenService.complete (first attempt)
locks.lock(userId);                       // User first
tokens.consume(hash, userId, now);        // then the token
emailChangeCodes.discard(...);            // then the code row: opposite of a proof
```

## Code after
```java
// PasswordResetTokenService.complete: unchanged order, token, code row, User
UUID userId = tokens.consume(ResetTokens.hash(token), now).orElseThrow(...);
emailChangeCodes.discard(EmailChangeWriter.Target.ofUser(new UserId(userId)));
users.updatePasswordHashIfActive(userId, newPasswordHash, now);
```

## Prevention / lessons
`docs/standards/concurrency.md#locking-rule` now states the order that works. A proposed lock order is checked against every path that takes two of the rows, and against the tests' park points, before it is implemented.

## Verification
`PasswordChangeResetRaceIT`, `PasswordResetRaceIT`, `VerificationCodeRaceIT`, `EmailChangeCredentialRaceIT`, `GoogleLinkRaceIT`, `SellerRegistrationTokenRaceIT` pass; the identity/notification/user run still fails G12 (3 tests) and G15.
