# A correct verification that waited on another correct one answers 'expired'

- **Date/time found:** 2026-12-19 17:41 (+07:00)
- **Status:** resolved
- **Severity:** low
- **Module / feature:** identity / email verification
- **Found by:** transaction-locking review on `docs/idempotency-rules`; confirmed by the failing race test, then by the passing re-run after the fix (`VerificationCodeRaceIT.secondCorrectSubmissionStillSucceeds`)
- **Fixed by:** `uncommitted`

## What
In `VerificationCodeService.check`, a submission that waited on the code row while another correct submission verified the email and deleted the code got 0 rows from `claimAttempt` and answered `EXPIRED`, where the rule is the already-verified success.

## Root cause
The verified check ran before the wait, and nothing looked again after it.

## Fix
When `claimAttempt` returns 0 or the row is gone, `verifiedMeanwhile` re-reads the verified state and answers `VERIFIED`. `check` does not lock the User: a wrong guess never needs it, and holding it would block a Reset.

## Lesson
After a wait on a row, re-read the state the wait could have changed.
