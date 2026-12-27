# A Reset link issued before a password change still works after it

- **Date/time found:** 2026-12-19 17:41 (+07:00)
- **Status:** resolved
- **Severity:** high
- **Module / feature:** identity / password reset, password change
- **Found by:** transaction-locking review on `docs/idempotency-rules`; confirmed by the failing race test, then by the passing re-run after the fix (`PasswordChangeResetRaceIT.resetLinkIsRefusedAfterAPasswordChange`)
- **Fixed by:** `uncommitted`

## What
`AccountService.changePassword` did not invalidate the User's open Reset link. After the change, the old link still reset the password, so a link mailed before the change (or stolen) could undo it.

## Root cause
Nothing tied a Reset link to the password it was issued against.

## Fix
`changePassword` runs `PasswordResetTokenRepository.deleteByUserId` before it locks the User, in the same transaction as the change.

## Lesson
A credential change has to name every credential row it ends. The list is in `concurrency.md#locking-rule`.
