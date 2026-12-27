# Two resends on a missing code row: the loser hits the unique key

- **Date/time found:** 2026-12-19 17:41 (+07:00)
- **Status:** resolved
- **Severity:** medium
- **Module / feature:** identity / email verification
- **Found by:** transaction-locking review on `docs/idempotency-rules`; confirmed by the failing race test, then by the passing re-run after the fix (`VerificationCodeRaceIT.resendsOnAMissingRowBothSucceed`)
- **Fixed by:** `uncommitted`

## What
`VerificationCodeService.storeAndPublish` ran `replaceCode`, and on 0 rows `save`. Two resends both saw 0 and both inserted, so the second failed on `uk_email_verification_codes_user_id` with a 500.

## Root cause
Check-then-insert with a unique key that was not mapped to success.

## Fix
One statement, `EmailVerificationCodeRepository.upsert` (`INSERT ... ON CONFLICT (user_id) DO UPDATE`), like the Reset token and Pending email upserts already used.

## Lesson
A one-row-per-User table is written by one upsert, never by update-then-insert.
