# A listed email never became ADMIN through Google sign-in or an Email change proof

- **Date/time found:** 2026-12-19 20:40 (+07:00)
- **Status:** resolved
- **Severity:** medium
- **Module / feature:** identity / Admin bootstrap
- **Found by:** failing tests in `.scratch/auth-concurrency-audit/verification-reset-report.md`: `AdminGrantPolicyIT.googleSignInGrantsAdmin`, `emailChangeProofGrantsAdmin`
- **Fixed by:** uncommitted

## What
`AdminBootstrapService.grantIfListed` was called only after an Email verification and a Password reset. A User who became verified by Google sign-in or by proving a Pending email stayed BUYER although their email is on the list (ADM-19, ADM-20).

## Root cause
The grant was added to the two flows that existed when it was written; the other two ways to become verified were not listed.

## Fix
`GoogleAccountService` (new User, and takeover/link) and `EmailChangeWriter.check` call `grantIfListed`; Google reloads the roles so the Session token carries ADMIN. Guarded by the two tests.

## Lesson
List every place an email becomes verified when a rule depends on "verified".
