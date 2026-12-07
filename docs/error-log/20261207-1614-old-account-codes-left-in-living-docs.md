# security.md and the living accounts-and-auth spec still name the old `USER_*` account codes

- **Date/time found:** 2026-12-07 16:14 (+07:00)
- **Status:** resolved
- **Severity:** medium
- **Module / feature:** identity / identity-module tickets 02 and 05
- **Found by:** code-review (Standards and Spec axes) of `4f7f2f9...HEAD` on `refactor/identity-module`
- **Fixed by:** `2686c04` docs(identity): fix the errors the review found

## What
Ticket 02 requires that "the standards, `CONTEXT.md`, the living specs and their tickets (`accounts-and-auth`, `addresses`)" use the new names. Its box is ticked. Ticket 05's search box is ticked too, and its comment says the search "finds nothing". But `IdentityErrorCode` declares `IDENTITY_*` codes, and these documents still use the old names:
- `docs/standards/security.md:43` (`USER_EMAIL_NOT_VERIFIED`), `:56` (`USER_ADMIN_NOT_SUSPENDABLE`) and `:86` (`USER_LOGIN_LOCKED`). security.md was edited on this branch, but these lines were missed.
- `.scratch/accounts-and-auth/spec.md` (`Status: living`), about lines 152–213, and its issues 02–07.

## Root cause
The ticket 05 search looked for module, package and schema names. It did not look for the old code strings.

## Fix
None yet. Fix: replace every `USER_*` account code with its `IDENTITY_*` name in security.md and in the living accounts-and-auth spec and its tickets. Leave the address codes (`USER_ADDRESS_*`) and the history records unchanged. Then re-run a search for `USER_` that excludes `USER_ADDRESS_`.

## Lesson
A rename's completion search includes every renamed identifier string, not only the module and package names.
