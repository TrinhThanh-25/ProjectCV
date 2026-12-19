# Reset request and Reset submit lock the User and token rows in opposite order

- **Date/time found:** 2026-12-19 17:41 (+07:00)
- **Status:** resolved
- **Severity:** medium
- **Module / feature:** identity / password reset
- **Found by:** transaction-locking review on `docs/idempotency-rules`; confirmed by the failing race test, then by the passing re-run after the fix (`PasswordResetRaceIT.consumptionAndReplacementDoNotDeadlock, manyReplacementsRacingAnOldTokenSubmit`)
- **Fixed by:** `uncommitted`

## What
`PasswordResetTokenService.issueFor` locked the User (`lockIfActive`) and then wrote the token (`upsert`); `complete` consumed the token and then updated the User. A request and a submit for one User deadlocked, so one failed. Related to the 2026-12-13 entry `20261213-1019-suspension-and-reset-deadlock-with-email-change-proof.md`, which fixed the submit's order against an Email change proof but not the request's.

## Root cause
No fixed lock order across `users` and `password_reset_tokens`.

## Fix
`issueFor` writes the token first and then locks the User, the order the submit already used. If the User turns out to be suspended it marks the transaction rollback-only, so the upsert is undone and no mail is sent.

## Lesson
Order: credential rows, then the User row. See `concurrency.md#locking-rule`.
