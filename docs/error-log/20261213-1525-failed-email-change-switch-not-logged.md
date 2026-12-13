# A failed Email change switch logs nothing, though the spec asks for the outcome

- **Date/time found:** 2026-12-13 15:25 (+07:00)
- **Status:** open
- **Severity:** low
- **Module / feature:** identity / profile-and-avatar ticket 04
- **Found by:** code-review Spec axis on `feat/profile-and-avatar` (e079c4d...cc31839)
- **Fixed by:** none yet

## What
The spec's Observability row says: "A switch logs the User ID and the outcome." Only the success path logs (`EmailChangeCodeService.java:99`, "Email changed for user {}"). In `EmailChangeService.prove` (lines 70-83), the 409 `IDENTITY_EMAIL_TAKEN` rollback and the wrong, expired or burned code all throw without logging.

## Root cause
The log line was added where the switch happens, not where the outcome is decided.

## Fix
None yet. Log the User ID and the outcome (switched, taken, wrong, expired) in `prove`, and extend `EmailChangeLoggingIT` to cover it.

## Lesson
"Logs the outcome" covers every outcome, not just the success path.
