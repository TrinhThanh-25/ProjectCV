# 06: Login lockout

**What to build:** After 5 wrong passwords in a row, an account can't log in for 15 minutes, even with the right password. The User is told how long to wait. A correct password resets the count.

**Blocked by:** 03 (Login)

**Status:** done

Spec: [Accounts and auth](../spec.md), stories 39–42, 44 and 45, decisions 9 and 21.

- [x] A new expand-only migration adds to each User a count of consecutive failed attempts and a locked-until time.
- [x] The 5th consecutive failure locks the account for a fixed 15 minutes. Locking also resets the count, so a single failure after the lock ends doesn't lock it again.
- [x] While the account is locked, login returns 423 `IDENTITY_LOGIN_LOCKED` with `Retry-After` (the seconds left, at least 1), even when the password is right. Attempts during the lock aren't counted.
- [x] A successful login resets the count and clears a lock that has run out.
- [x] An unknown email changes no counter and still returns 401 `IDENTITY_INVALID_CREDENTIALS`.
- [x] A failed attempt is counted in its own transaction, so the count survives the error that follows. The increment and the lock are atomic updates, so failures sent at the same moment can't undercount ([concurrency.md](../../../docs/standards/concurrency.md)).
- [x] The Sessions the User already has keep working while the account is locked.
- [x] Ticket 07 can reuse the operations that check the lock and record a failure.
- [x] `IDENTITY_LOGIN_LOCKED` is declared, and the OpenAPI spec is regenerated.
- [x] Tests, through the HTTP API with a fixed clock:
  - four failures don't lock the account, and the fifth does;
  - a success resets the count;
  - the lock ends, and the right password then logs in;
  - an unknown email changes no counter;
  - more failures than the threshold (for example 12 against 5) sent at the same moment still lock the account, and afterwards the persisted failed-attempt count and locked-until time are consistent (the lock is set once, the count has not been undercounted).

## Requirements → tests

| Requirement | Test |
|---|---|
| Stories 39–42 (5th failure locks, `Retry-After`, success resets) | `LoginLockoutIT.locksOnTheFifthFailure`, `.successResetsTheCount`, `.lockExpires` |
| Story 41 (unknown email counts nothing) | `LoginLockoutIT.unknownEmail` |
| Story 44 (existing Sessions keep working) | `LoginLockoutIT.locksOnTheFifthFailure` (the lock leaves Sessions alone) |
| Failure during the lock not counted | `LoginAttemptServiceIT.failureDuringTheLockIsNotCounted`, `.failureAfterTheLockIsCounted` |
| Story 45, threshold race (more than the threshold) | `LoginLockoutIT.concurrentFailuresAboveTheLimitDoNotCarryOver` (12 against 5); `LoginLockoutIT.concurrentFailuresCannotUndercount` sends exactly 5 |

**Contended writes:** 

- **The failed-attempt count and the lock.** An atomic update, race-tested by `LoginLockoutIT.concurrentFailuresAboveTheLimitDoNotCarryOver`: 12 failures at once lock once and none carries over. `concurrentFailuresCannotUndercount` sends exactly the threshold (5), so it is not the threshold race the standard asks for; the 12-failure test is. Neither uses `RaceSupport.raceAll` yet (standards review IMP-12).
