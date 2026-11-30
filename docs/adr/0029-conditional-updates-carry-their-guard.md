# ADR-0029: A conditional UPDATE carries every guard its write depends on

- Status: Accepted
- Date: 2026-11-30

## Context
ADR-0008 makes the database enforce concurrency, and concurrency.md shows the pattern for stock and vouchers: an atomic UPDATE whose `WHERE` clause holds the rule (`available >= :q`, `used < max`). It did not say what to do when the rule is checked somewhere other than the UPDATE.

The Login lockout (accounts-and-auth ticket 06) checked "is the account locked?" on a `User` loaded before the password hash. It then counted the failure with an unconditional `failed_login_count + 1`. When more than 5 wrong passwords arrived at once, the ones that passed the check before the lock was set were still counted after it. The lock had already reset the count, so they counted toward the *next* lock, which then came sooner than five failures. The parallel test sent exactly 5 requests, the threshold, so it never had a request left over to show this. See [error 0004](../error-log/0004-lockout-counts-failures-during-the-lock.md).

## Decision
In [concurrency.md](../standards/concurrency.md#conditional-updates):
- When a write is only allowed while some condition holds, and a concurrent write can change that condition, the condition is in the write's own `WHERE` clause (or the row is locked first). A check on an entity loaded earlier is only a fast path that picks the error response. It never stands in for the guard.
- The row count of the conditional UPDATE is what decides. Code that needs to know whether the write happened reads that count.
- A concurrency test for a threshold sends more parallel requests than the threshold, so that some arrive after it is crossed. It then asserts the state after the extra requests, not only that the threshold was reached.

This adds a standard. It supersedes no earlier ADR.

## Rejected alternatives
- **`SELECT … FOR UPDATE` before every check:** correct, but it holds a row lock across the password hash, which is the slow part of login, and so serialises a User's logins. A guard in the `WHERE` clause needs no lock.
- **`@Version` optimistic locking on `User` for the counters:** a lost race would become a retry or a 409. For a counter, an atomic increment is simpler and never fails.
- **Fix the lockout only, with no rule:** the same shape (check on a loaded entity, then an unconditional write) is about to appear for verification-code attempts, voucher limits and order state. It should be caught in review.

## Consequences
- `UserRepository.incrementFailedLogins` counts a failure only while the account is not locked.
- Reviewers look for a check on a loaded entity followed by an unconditional bulk UPDATE, and ask where the guard is.
- Existing concurrency tests at exactly the threshold get a variant above it when they are next touched.
