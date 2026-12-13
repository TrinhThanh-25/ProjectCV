# architecture.md module rows not updated for the new `notification` listeners and the `ImageUrls` move

- **Date/time found:** 2026-12-13 15:25 (+07:00)
- **Status:** resolved
- **Severity:** low
- **Module / feature:** notification, platform / profile-and-avatar
- **Found by:** code-review Standards axis on `feat/profile-and-avatar` (e079c4d...cc31839)
- **Fixed by:** `e706d4d` refactor(platform): bind the image base URL in platform as marketplace.images.public-base-url

## What
The standards README and the CLAUDE.md "Done means" list say every document the change invalidates is updated in the same commit. In architecture.md's module table, the `notification` row still limits its identity events to "(registration, verification, reset, suspension and reinstatement events)". But `notification` now also handles `EmailChangeRequestedEvent`, `UserEmailChangedEvent` and `UserDisplayNameChangedEvent` (`EmailChangeEmailService`, `RecipientDirectoryService`). The `platform` row does not say that `platform` now owns the `ImageUrls` bean.

## Root cause
Tickets 03, 05 and the 20261213-1445 fix changed what a module owns or handles, but nobody re-checked the module table afterwards.

## Fix
The `notification` row lists the Email change and display name events, and the `platform` row names the `ImageUrls` bean and its property.

## Lesson
After adding a listener or moving a bean across modules, re-read that module's row in architecture.md.
