# Racing Shop writes answered 409 CONCURRENT_MODIFICATION where the rule is last write wins

- **Date/time found:** 2026-12-19 20:40 (+07:00)
- **Status:** resolved
- **Severity:** medium
- **Module / feature:** shop / profile, deactivate, reactivate
- **Found by:** failing tests in `.scratch/auth-concurrency-audit/verification-reset-report.md`: `ShopRaceIT.concurrentReplacementsAreLastWriteWins`, `updateRacingDeactivation`, `CatalogRulesIT.concurrentDeactivations`, `concurrentReactivations` (G10)
- **Fixed by:** uncommitted

## What
`ShopWriter.replace` and `setActive` read the Shop without a lock and wrote with `@Version`. Of two racing writers the second got `409 CONCURRENT_MODIFICATION`, so a profile update racing a deactivation lost one of them to an error the client cannot act on.

## Root cause
Optimistic locking was used where the rule (SHP-30/40/41/43/44) is that both writes succeed and the last one wins.

## Fix
`ShopRepository.findLockedByOwnerId` (`PESSIMISTIC_WRITE`) is used by both writes, so they queue. Guarded by the four tests above.

## Lesson
Choose the lock by the rule: last write wins needs a row lock, a conflict answer needs `@Version`.
