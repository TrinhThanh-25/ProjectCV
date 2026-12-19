# A suspended User could register as a Seller

- **Date/time found:** 2026-12-19 20:40 (+07:00)
- **Status:** resolved
- **Severity:** high
- **Module / feature:** identity / Seller registration
- **Found by:** failing tests in `.scratch/auth-concurrency-audit/verification-reset-report.md`: `AdminGrantPolicyIT.suspendedUserCannotRegisterAsSeller` (ADM-48)
- **Fixed by:** uncommitted

## What
`SellerRegistrationService.register` granted SELLER to a User whose status was SUSPENDED and answered 200 with new tokens. A suspension ends Sessions, but an access token stays valid for its lifetime, so a suspended User could still call this endpoint.

## Root cause
The method checked only that the email was verified, never the status.

## Fix
`register` first calls `AuthService.lockActive`, which answers 403 `IDENTITY_ACCOUNT_SUSPENDED` and locks the row. Guarded by the test.

## Lesson
Every write on an account re-checks the status under the User lock (concurrency.md#locking-rule).
