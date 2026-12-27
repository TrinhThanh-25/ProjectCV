# Tables were never truncated between tests

- **Date/time found:** 2026-12-05 09:00 (+07:00)
- **Status:** resolved
- **Severity:** medium
- **Module / feature:** platform / test infrastructure (T1, IMP-05)
- **Found by:** the standards review of the tests, build and CI (`.scratch/standards-review/full-review-tests-build-ci.md`), on `feat/accounts-and-auth`
- **Fixed by:** `4bc2f1e` test(platform): truncate every table before each integration test

## What
testing.md#infrastructure says "Tables are truncated between tests", but `testsupport` had no truncation step, and `application-test.yml` and `AdminBootstrapServiceIT` said "Users are never truncated". Tests stayed isolated only because each used a unique email, so a test that counted rows or used a fixed value could see rows left by an earlier test.

## Root cause
The rule was tagged *(review)* only, and the first integration tests were written with unique data, so nothing failed and nobody noticed that the infrastructure part of the rule was missing.

## Fix
Added `DatabaseCleanupListener`, registered by `@IntegrationTest`. Before each test it truncates every base table except Flyway's per-module history tables (`flyway_schema_history_<module>`). `DatabaseCleanupIT` proves that a row stored by one test is gone in the next, and that the Flyway history survives. The "never truncated" comments were removed. The first version excluded only a table named `flyway_schema_history`, which would have wiped the real per-module tables. The test run caught it.

## Lesson
When a standard names infrastructure ("tables are truncated"), the same change adds the infrastructure and a test of it. Check real table names with a first run before writing an exclusion.
