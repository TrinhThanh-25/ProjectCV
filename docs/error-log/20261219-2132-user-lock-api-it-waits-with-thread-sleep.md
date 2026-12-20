# UserLockApiIT waits with Thread.sleep

- **Date/time found:** 2026-12-19 21:32 (+07:00)
- **Date/time resolved:** 2026-12-20
- **Status:** resolved
- **Severity:** low
- **Module / feature:** identity / user-row lock
- **Found by:** architecture survey on `docs/idempotency-rules` (`.scratch/architecture-review/2026-12-19-survey.md`, candidate 5)
- **Fixed by:** the sleep was replaced by `MethodGate.awaitBlockedOnLock` (architecture-review ticket 01)

## What
`src/test/java/com/trinhthanh/marketplace/identity/internal/service/UserLockApiIT.java:95` calls `Thread.sleep(500)` to wait for a competing transaction to block. testing.md bans `Thread.sleep` (use Awaitility). On a slow machine 500 ms may not be enough, so the test can pass without proving that the second transaction waited.

## Root cause
The rule was missed. `MethodGate.awaitBlockedOnLock` already exists for this.

## Fix
Decided 2026-12-20: replace the sleep with `MethodGate.awaitBlockedOnLock`. Code fix: ticket in `.scratch/architecture-review/`.

## Lesson
A race test waits on the lock it means to prove, not on a clock.
