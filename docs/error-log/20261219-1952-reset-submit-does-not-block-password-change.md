# A Reset submit that consumed its link does not stop a racing password change

- **Date/time found:** 2026-12-19 17:41 (+07:00)
- **Status:** resolved
- **Severity:** high
- **Module / feature:** identity / password reset, password change
- **Found by:** transaction-locking review on `docs/idempotency-rules`; confirmed by the failing race test, then by the passing re-run after the fix (`PasswordChangeResetRaceIT.changeRacingAResetSubmitHasOneWinner`)
- **Fixed by:** `uncommitted`

## What
`AccountService.changePassword` (src/main/java/com/trinhthanh/marketplace/identity/internal/service/auth/AccountService.java) locked the User only through `lockIfPasswordHashIs` and never touched the Reset token. A Reset submit that had consumed its link but not yet written the User did not stop it: the change locked the old hash, wrote and committed, and the submit then overwrote the new password. Both answered success.

## Root cause
The submit holds the token row, the change did not wait on it, and neither re-checked the hash after the other.

## Fix
`changePassword` deletes the User's Reset token first, so it waits for a submit that holds that row, then locks the User and compares the hash on the locked row (`UserLocks.lock(...).passwordHashIs(checkedHash)`). The loser is refused 422 `IDENTITY_CURRENT_PASSWORD_INCORRECT`.

## Lesson
Two writers of one credential must meet on a row they both lock. Recorded as the locking rule in `docs/standards/concurrency.md#locking-rule`.
