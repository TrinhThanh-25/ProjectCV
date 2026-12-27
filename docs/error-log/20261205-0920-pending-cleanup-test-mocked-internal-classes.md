# A unit test mocked three internal media classes

- **Date/time found:** 2026-12-05 09:20 (+07:00)
- **Status:** resolved
- **Severity:** medium
- **Module / feature:** media / tests (T4, IMP-13)
- **Found by:** the standards review of the tests, build and CI (`.scratch/standards-review/full-review-tests-build-ci.md`), on `feat/accounts-and-auth`
- **Fixed by:** `06a22e5` test(media): replace the mocked cleanup test, move MediaApiIT and fix test clocks

## What
`PendingImageCleanupServiceTest` mocked `StaleImageBatches`, `ImageStorage` and the `DiscardedImage` projection. None is a module API boundary, so testing.md#test-rules ("Mockito is used only at module API boundaries") was broken.

## Root cause
The only way to make a storage failure happen in a test was a mock, and the integration test had no failing storage.

## Fix
Added `storageFailureDoesNotStopTheBatch` to `PendingImageCleanupIT`, with a wrapper `ImageStorage` that fails the delete of one chosen key and delegates the rest to the real MinIO. Breaking the production catch makes the test fail, which proves it guards the behaviour. The mock test was removed because it mocked internal classes, and the integration test now covers the same case against real storage and Postgres.

## Lesson
A failure of an adapter is simulated by wrapping the real adapter, not by mocking internals.
