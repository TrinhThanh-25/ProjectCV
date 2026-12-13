# Ticket 05 names `EmailChangeNoticeIT.refreshTokenAndGoogleLinkSurviveTheSwitch`, which does not exist

- **Date/time found:** 2026-12-13 15:25 (+07:00)
- **Status:** open
- **Severity:** low
- **Module / feature:** identity / profile-and-avatar ticket 05
- **Found by:** code-review Spec axis on `feat/profile-and-avatar` (e079c4d...cc31839)
- **Fixed by:** none yet

## What
`.scratch/profile-and-avatar/issues/05-after-the-switch-and-recipient-directory.md:30` maps story 21 to `EmailChangeNoticeIT.refreshTokenAndGoogleLinkSurviveTheSwitch`. The code has two tests instead: `refreshTokenSurvivesTheSwitch` and `googleLinkSurvivesTheSwitch` (`EmailChangeNoticeIT.java:78,98`). The behaviour is covered, but the table names a test that is not there. The "Done means" list requires each test named in the ticket's table to exist.

## Root cause
The test was split during implementation, and the ticket table was not updated.

## Fix
None yet. Update the ticket table to name both tests.

## Lesson
After renaming or splitting a test, grep the ticket tables for the old name.
