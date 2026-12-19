# A Google sign-in links to a User who no longer owns the email

- **Date/time found:** 2026-12-19 17:41 (+07:00)
- **Status:** resolved
- **Severity:** high
- **Module / feature:** identity / Google sign-in
- **Found by:** transaction-locking review on `docs/idempotency-rules`; confirmed by the failing race test, then by the passing re-run after the fix (`GoogleLinkRaceIT.googleAccountIsNotLinkedToAUserWhoNoLongerOwnsTheEmail`)
- **Fixed by:** `uncommitted`

## What
`GoogleAccountService.signIn` found the User by email with no lock, and `lockActive` re-checked only the status. If the User moved the email to another address in between, the Google account was still linked to them (and an unverified takeover cleared their password and Sessions).

## Root cause
The lookup key (the email) was not re-checked on the locked row.

## Fix
`linkExisting` locks the User and compares `locked.email()` with the email. If it differs it returns empty, and `signIn` looks the email up again (up to 3 times, then 409 `IDENTITY_GOOGLE_ACCOUNT_CONFLICT`).

## Lesson
A lookup by a mutable column is re-checked under the lock.
