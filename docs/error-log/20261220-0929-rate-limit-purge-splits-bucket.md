# Rate-limit bucket purge could split a bucket and double a key's quota

- **Date/time found:** 2026-12-20 09:24 (+07:00)
- **Date/time resolved:** 2026-12-20 09:40 (+07:00)
- **Status:** resolved
- **Severity:** medium
- **Module / feature:** platform / rate limit (`Bucket4jRateLimiter`)
- **Related issue / spec:** `.scratch/architecture-review/issues/01-fix-verified-test-breaks.md` (blocked its `verify`)
- **Related commits:**
  - Introduced by: the original `Bucket4jRateLimiter` (before e4333ab~1)
  - Fixed by: the commit that adds this entry
- **Related branch / PR:** `docs/idempotency-rules`

## What occurred
`BucketLifecycleRaceTest.purgeRacingFirstConsumptionNeverDoublesTheQuota` failed on every run (26-33 s), also on e4333ab~1. Reproduce: `./mvnw -Dtest=BucketLifecycleRaceTest test`.

```text
keys granted more than their capacity of 1 because a purge split the bucket
```

## Evidence
- **Failing test or command:** the command above, red before the fix and green after.
- **Database state / request:** n/a (in-memory limiter).

## Root cause
`check` looked the bucket up (`computeIfAbsent`) and consumed from it in a second step. `purge` (`values().removeIf`) may drop a full bucket between those steps. A caller that already holds the dropped bucket consumes its token, and the next caller creates a fresh bucket and consumes again, so one key gets two quotas. The test was right: a real race in production code, not a flawed test.

## Risks it brings
A key (login, reset) could get up to 2x its limit when a purge (every 1024 calls) lands on its first request. Low likelihood, low impact per key, but it weakens brute-force protection.

## How we solved it
Consumption now runs inside `ConcurrentMap.compute` and `purge` uses `computeIfPresent` per key, so the two are atomic per key. The test is unchanged. Rejected: a lock around the whole limiter (serialises all keys).

## Code before
```java
Entry entry = buckets.computeIfAbsent(limit + '|' + key, ignored -> newEntry(configured));
ConsumptionProbe probe = entry.bucket().tryConsumeAndReturnRemaining(1);
...
buckets.values().removeIf(entry -> entry.bucket().getAvailableTokens() >= entry.capacity());
```

## Code after
```java
buckets.compute(limit + '|' + key, (ignored, existing) -> { /* create if absent, consume, store probe */ });
...
buckets.computeIfPresent(key, (ignored, entry) -> full(entry) ? null : entry);
```

## Prevention / lessons
A lookup followed by a use on a map whose entries another thread may remove needs one atomic map operation. The stress test already guards this.

## Verification
`./mvnw -Dtest=BucketLifecycleRaceTest test` green; `spotless:apply` clean. Full `verify` not run (only the affected test, as the user asked).
