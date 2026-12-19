# Email change start stores a Pending email after the password it checked was replaced

- **Date/time found:** 2026-12-19 17:41 (+07:00)
- **Status:** resolved
- **Severity:** high
- **Module / feature:** identity / email change
- **Found by:** transaction-locking review on `docs/idempotency-rules`; confirmed by the failing race test, then by the passing re-run after the fix (`EmailChangeCredentialRaceIT.startVerifiedBeforeAPasswordChangeIsRefused, startVerifiedBeforeAResetLeavesNoPendingEmail, startVerifiedBeforeAGoogleTakeoverLeavesNoPendingEmail`)
- **Fixed by:** `uncommitted`

## What
`EmailChangeService.start` checked the password against a hash read with no lock, then `EmailChangeWriter.issue` stored the Pending email and mailed a code. A password change, a Reset (which deletes Pending email rows) or a Google takeover that committed in between was ignored: the start answered 202, and after a Reset the row the Reset had deleted came back.

## Root cause
The write did not re-check the credential it was authorised by.

## Fix
`issue` takes the checked hash. It writes the row, then locks the User and refuses with `IDENTITY_CURRENT_PASSWORD_INCORRECT` if the locked hash differs or the User is suspended, which rolls the row back.

## Lesson
A write authorised by a credential check re-checks that credential under the lock.
