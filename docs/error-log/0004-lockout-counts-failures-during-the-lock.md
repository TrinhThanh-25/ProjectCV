# 0004 — Login lockout counted failures that arrived during the lock

- **Date/time found:** 2026-11-30 23:10 (+07:00)
- **Date/time resolved:** 2026-11-30 23:45 (+07:00)
- **Status:** resolved
- **Severity:** medium
- **Module / feature:** user / login lockout
- **Related issue / spec:** `.scratch/accounts-and-auth/issues/06-login-lockout.md`
- **Related commits:**
  - Introduced by: `b5322e5` feat(user): add accounts and auth
  - Fixed by: `e6e6833` fix(user): stop counting failed logins while the account is locked
- **Related branch / PR:** `feat/accounts-and-auth`, [PR #7](https://github.com/TrinhThanh-25/ProjectCV/pull/7)

## What occurred
Found in the two-axis code review of accounts-and-auth (the Spec axis). Ticket 06 says "Attempts during the lock aren't counted". When more than 5 wrong passwords for one account arrive at the same moment, the ones processed after the fifth one set the lock were still counted. The lock resets the count to 0, so these leftovers counted toward the *next* lock. Once the first lock ran out, the account locked again after fewer than 5 new failures.

To reproduce, send 12 wrong-password logins for one account in parallel. After the lock is set, `failed_login_count` is 2 instead of 0.

```text
[ERROR] LoginAttemptServiceIT.failureDuringTheLockIsNotCounted:41
expected: 0
 but was: 1
```

## Evidence
- **Logs:** n/a. Nothing is logged: every request returns a correct 401 or 423. Only the counter is wrong.
- **Failing test or command:** `./mvnw -Dit.test=LoginAttemptServiceIT -Dtest=AuthRateLimitTest,DomainExceptionTest -Djacoco.skip=true verify`, run before the fix:
  - `failureDuringTheLockIsNotCounted` fails (`expected: 0 but was: 1`).
  - `failureAfterTheLockIsCounted` passes.
- **Parallel test:** `LoginLockoutIT#concurrentFailuresAboveTheLimitDoNotCarryOver` (12 threads), run twice against the unfixed query, fails both times with `but was: 2`. That is 12 failures minus the 10 used by two locks.
- **Stack trace:** see above.
- **Database state:** `select failed_login_count, locked_until from identity.users where email = ?` returns `failed_login_count = 1` (or 2 in the parallel test), with `locked_until = NOW + 15 min`.
- **Request / response:** n/a. Every response is 401 or 423 as specified.
- **Screenshots / files:** n/a

```text
[ERROR] Tests run: 1, Failures: 1, Errors: 0, Skipped: 0 -- in ...LoginLockoutIT
 but was: 2
```

## Root cause
The trigger is a burst of parallel wrong passwords. The underlying cause is a check-then-write split across two reads of the row:
1. `AuthService.login` (and `PasswordService.change`) checks the lock on a `User` loaded *before* the slow password hash.
2. `LoginAttemptService.recordFailure` then counts the failure with an **unconditional** `failed_login_count + 1`.

A request that passed step 1 just before a parallel request set the lock still ran step 2. The guard "only count while not locked" lived only in the stale read, not in the write. The existing parallel test sent exactly 5 requests, the threshold, so no request was left over to expose it.

## Risks it brings
- Wrong security behaviour: after a burst, the next lock comes sooner than 5 failures. A legitimate User who mistypes once or twice after a lock ends can be locked again.
- It makes the accepted "anyone can keep an account locked" risk cheaper: a burst buys more than one lock.
- Likelihood is low (it needs more than 5 parallel failures). The impact is limited to availability of login, with no data or money at stake.

## How we solved it
- The guard moved into the write. `incrementFailedLogins` counts only `where u.lockedUntil is null or u.lockedUntil <= :now`. The pre-hash check stays as the fast path that returns 423 with `Retry-After`.
- Rejected:
  - `SELECT … FOR UPDATE` before the check: it holds a row lock across the password hash and serialises a User's logins.
  - `@Version` on the counter update: it would turn a lost race into a retry or a 409.
- Tests added: `LoginAttemptServiceIT` (deterministic: a failure recorded while locked is not counted, and one after the lock is) and `LoginLockoutIT#concurrentFailuresAboveTheLimitDoNotCarryOver` (12 parallel failures).

## Code before
```java
// file: src/main/java/com/trinhthanh/marketplace/user/internal/repository/UserRepository.java
@Query("""
        update versioned User u
        set u.failedLoginCount = u.failedLoginCount + 1, u.updatedAt = :now
        where u.id = :id
        """)
int incrementFailedLogins(@Param("id") UUID id, @Param("now") Instant now);
```

## Code after
```java
// file: src/main/java/com/trinhthanh/marketplace/user/internal/repository/UserRepository.java
@Query("""
        update versioned User u
        set u.failedLoginCount = u.failedLoginCount + 1, u.updatedAt = :now
        where u.id = :id and (u.lockedUntil is null or u.lockedUntil <= :now)
        """)
int incrementFailedLogins(@Param("id") UUID id, @Param("now") Instant now);
```

## Prevention / lessons
- New rule: [concurrency.md#conditional-updates](../standards/concurrency.md#conditional-updates), from [ADR-0029](../adr/0029-conditional-updates-carry-their-guard.md).
  - A conditional write carries its own guard. A check on a loaded entity is only a fast path.
  - A threshold's concurrency test sends more requests than the threshold.
- In review, look for a check on a loaded entity followed by an unconditional bulk UPDATE. The same shape is coming for Verification-code attempts and voucher limits.

## Verification
- Before the fix: `LoginAttemptServiceIT` red (`expected: 0 but was: 1`); the 12-thread `LoginLockoutIT` test red twice (`but was: 2`).
- After the fix: `./mvnw -Dit.test='LoginAttemptServiceIT,LoginLockoutIT,RegisterAndLoginIT,RefreshIT,SessionCleanupIT,ChangePasswordIT' verify` passes 45 tests.
- `./mvnw spotless:apply` and `./mvnw verify`: green (186 unit tests, 89 integration tests).
