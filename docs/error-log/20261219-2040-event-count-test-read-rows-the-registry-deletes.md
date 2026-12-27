# `ProfileIdempotencyTargetIT` counted event rows that `completion-mode: delete` removes

- **Date/time found:** 2026-12-19 20:40 (+07:00)
- **Status:** resolved
- **Severity:** low
- **Module / feature:** user (tests) / NEV-08
- **Found by:** failing tests in `.scratch/auth-concurrency-audit/verification-reset-report.md`: `ProfileIdempotencyTargetIT.sameKeyRenamePublishesOneEvent` (G2)
- **Fixed by:** uncommitted

## What
The test counted `event_publication` rows for one rename and got 0, because a handled event row is deleted (`spring.modulith.events.completion-mode: delete`). Entry 0005 recorded the same trap in another test.

## Root cause
The test assumed published events stay in the table.

## Fix
The test uses `@RecordApplicationEvents` and counts `UserDisplayNameChangedEvent`. No production change.

## Lesson
Count published events with `ApplicationEvents`, not with the registry table.
