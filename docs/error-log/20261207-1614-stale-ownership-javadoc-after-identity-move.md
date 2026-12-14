# Javadoc still names `platform`, `shared` or `user` as the owner of the types identity now owns

- **Date/time found:** 2026-12-07 16:14 (+07:00)
- **Status:** resolved
- **Severity:** low
- **Module / feature:** identity, user, notification / identity-module tickets 02–04
- **Found by:** code-review Standards axis of `4f7f2f9...HEAD` on `refactor/identity-module`
- **Fixed by:** `2686c04` docs(identity): fix the errors the review found

## What
These classes were moved, but their comments still describe the old ownership:
- `identity/internal/security/AccessTokenApi.java:9-10`: "{@code platform} owns the signing keys … The {@code user} module decides who gets a token".
- `identity/Role.java:3`: "Lives in {@code shared} because {@code platform} can't depend on {@code user}".
- `AccessTokenConverter.java:15`: "The contract {@code user} issues tokens against".
- `EmailVerificationRequestedEvent.java:8` and `PasswordResetRequestedEvent.java:8`: "cannot ask {@code user}".
- `notification` `Recipient.java:14` and `RecipientDirectoryService.java:10`: "from {@code user}'s events".
- `user/UserErrorCode.java:5`: "They move to the {@code user} module … (ticket 04)", even though the codes already live there.

## Root cause
The moves were done by package refactoring, and the docs search ran over `docs/` but not over Javadoc prose.

## Fix
None yet. Fix: rewrite each comment to name `identity` (or drop the "why it lives here" sentence once it no longer applies).

## Lesson
A module rename or move also searches `src/` comments for the old module name, not only imports.
