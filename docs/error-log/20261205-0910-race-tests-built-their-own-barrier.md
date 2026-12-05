# Ten race tests built their own executor and start latch

- **Date/time found:** 2026-12-05 09:10 (+07:00)
- **Status:** resolved
- **Severity:** medium
- **Module / feature:** user, media / test infrastructure (T3, IMP-12)
- **Found by:** the standards review of the tests, build and CI (`.scratch/standards-review/full-review-tests-build-ci.md`), on `feat/accounts-and-auth`
- **Fixed by:** `1a4c413` test(user): run the race tests on the shared start barrier

## What
testing.md#required-tests asks a race test to start the competing requests together on a shared start barrier (`RaceSupport.raceAll`). Ten tests (`RefreshIT`, `AddressDefaultIT`, `EmailVerificationIT`, `GoogleLinkExistingUserIT`, `GoogleTakeoverRaceIT`, `GoogleSignInIT`, `AdminSuspensionIT`, `AdminBootstrapServiceIT`, `RepeatConfirmIT`, `RegisterAndLoginIT`) built their own executor and latch. `RegisterAndLoginIT.racingRegistrations` had no barrier at all, so its two registrations were not guaranteed to overlap.

## Root cause
`RaceSupport` was added in Phase 4, after these tests were written, and it could only run identical tasks, so tests with different competing requests had no reason to move to it.

## Fix
Migrated all ten to `RaceSupport.raceAll`, and added an overload that takes a list of different tasks. `SuspensionRaceIT` keeps its own helper, because it forces one specific interleaving. All migrated classes pass.

## Lesson
Add the shared helper in the same change that writes the rule, and make it cover mixed requests, so no test has a reason to keep a private copy.
