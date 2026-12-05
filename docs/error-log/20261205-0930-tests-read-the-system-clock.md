# Two tests read the system clock with Instant.now()

- **Date/time found:** 2026-12-05 09:30 (+07:00)
- **Status:** resolved
- **Severity:** low
- **Module / feature:** platform / tests (S1)
- **Found by:** the standards review of the tests, build and CI (`.scratch/standards-review/full-review-tests-build-ci.md`), on `feat/accounts-and-auth`
- **Fixed by:** `06a22e5` test(media): replace the mocked cleanup test, move MediaApiIT and fix test clocks

## What
`SecurityContextCurrentUserTest` and `PlatformSchemaIT` called `Instant.now()`, although the test clock `TestInfrastructure.NOW` exists for deterministic time.

## Root cause
Both were written before or without checking the testing standard on time.

## Fix
Both now use `TestInfrastructure.NOW`.

## Lesson
Time in a test comes from `TestInfrastructure.NOW` or `TestClock`, never from the system clock.
