# `@Idempotent` in `platform.api` failed the module and architecture tests

- **Date/time found:** 2026-12-19 20:40 (+07:00)
- **Status:** resolved
- **Severity:** medium
- **Module / feature:** platform / idempotency
- **Found by:** failing tests in `.scratch/auth-concurrency-audit/verification-reset-report.md`: `ModularityTest`, `ArchitectureRulesTest.publicTypesLiveInTheirNamedInterface`, found by `./mvnw verify` stopping in the unit-test phase
- **Fixed by:** uncommitted

## What
Commit `4c68ae3` put the `@Idempotent` annotation in `platform.api`. Catalog, shop and user may not depend on `platform::api`, and only `*Api` types, records and enums may sit in an `api` folder. `verify` stopped before any integration test ran, so nothing after that commit had been verified.

## Root cause
The annotation was placed where the filter lives, without reading the dependency rules; no full `verify` was run after the commit.

## Fix
Moved to `shared.idempotency.Idempotent` (`shared` is open to every module) and updated the imports and `architecture.md`. `./mvnw test` then ran 284 tests with one failure, the known flaky `BucketLifecycleRaceTest`.

## Lesson
Run the unit and architecture tests after adding a public type, and run `verify` before a commit that adds a cross-module type.
