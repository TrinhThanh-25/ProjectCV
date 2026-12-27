# `MeIT.queryCountIsConstant` does not run with a Pending email, as ticket 03 requires

- **Date/time found:** 2026-12-13 15:25 (+07:00)
- **Status:** resolved
- **Severity:** low
- **Module / feature:** identity / profile-and-avatar ticket 03
- **Found by:** code-review Spec axis on `feat/profile-and-avatar` (e079c4d...cc31839)
- **Fixed by:** `5b3eb02` test(identity): run the Me query-count guard with a Pending email

## What
Ticket 03's requirements → tests table names "`MeIT.queryCountIsConstant` (ticket 01), run with a Pending email present". The test (`MeIT.java:90-105`) compares a User with one Role against a User with two, and neither starts an Email change. So the `email_change_codes` read in `MeQueryService.java:32-34` has no N+1 guard.

## Root cause
Ticket 03 widened a test that ticket 01 owns. The test was not revisited when ticket 03 was implemented.

## Fix
Both Users in `MeIT.queryCountIsConstant` start an Email change, and the test asserts `pendingEmail` is present before it compares the counts.

## Lesson
When a later ticket widens an earlier ticket's test, edit that test in the later ticket's commit.
