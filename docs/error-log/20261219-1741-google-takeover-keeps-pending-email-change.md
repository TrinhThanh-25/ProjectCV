# A Google takeover keeps the first registrant's Pending email

- **Date/time found:** 2026-12-19 17:41 (+07:00)
- **Status:** resolved
- **Severity:** high
- **Module / feature:** identity / Google sign-in, Email change
- **Found by:** transaction-locking review on `docs/idempotency-rules` (`.scratch/transaction-locking-review/report.md`, row 10)
- **Fixed by:** `uncommitted`

## What
`GoogleAccountService.linkExisting` (`src/main/java/com/trinhthanh/marketplace/identity/internal/service/google/GoogleAccountService.java:104-108`) clears the password, the lockout and every Session of an unverified User it takes over, but leaves `email_change_codes` (and the Reset token). A Password reset discards the Pending email for exactly this reason (`PasswordResetTokenService.java:100-103`). The first registrant still holds a 15-minute access token that cannot be revoked (`AccessToken.java:19`), so they can prove their own Pending email and move the account to their address.

## Root cause
"Remove whatever the first registrant set up" was implemented for the password, lockout and Sessions only. The other credential rows were not listed.

## Fix
In the takeover branch, `GoogleAccountService.linkExisting` locks the Reset token and Pending email rows, then the User row, and deletes both rows with the rest of the takeover. Guarded by `GoogleLinkExistingUserIT.takeoverDropsPendingEmailAndResetLink`.

## Lesson
A credential reset has to name every credential row it invalidates. Keep one list (Reset submit, takeover, and password change if the rule extends to it).

## Update 2026-12-19
Fixed with the identity locking-order change. The takeover takes the token and Pending-email rows before the User row, the same order as a Reset submit and a proof, so it cannot deadlock with them.
