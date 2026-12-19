# A Verification code resend stores and mails a code after the email became verified

- **Date/time found:** 2026-12-19 17:41 (+07:00)
- **Status:** resolved
- **Severity:** medium
- **Module / feature:** identity / email verification
- **Found by:** transaction-locking review on `docs/idempotency-rules`; confirmed by the failing race test, then by the passing re-run after the fix (`VerificationCodeRaceIT.resendWaitingOnASuccessfulVerificationIsRefused, manyResendsWaitingOnASuccessfulVerificationAreRefused, resendRacingACorrectVerificationLeavesNoLiveCode; PasswordResetVerificationRaceIT.staleResendAfterAResetIsRefused`)
- **Fixed by:** `uncommitted`

## What
`VerificationCodeService.request` read `isEmailVerified` from an unlocked `findById` and then stored a new code. A correct verification or a Reset submit that committed in between left a verified User with a live code, and the code was mailed.

## Root cause
The decision was made on a value read before the row it protects was locked.

## Fix
`request` writes the code row, then locks the User with `UserLocks.lock` and refuses 409 `IDENTITY_EMAIL_ALREADY_VERIFIED` if the locked row is verified. The exception rolls the code back, and the event is published only after the check.

## Lesson
Decide on the row the lock returns, not on one read earlier (`concurrency.md#locking-rule`).
