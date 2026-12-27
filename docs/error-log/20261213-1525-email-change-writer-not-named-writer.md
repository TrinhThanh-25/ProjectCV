# `EmailChangeCodeService` is a new transactional writer without the `*Writer` suffix

- **Date/time found:** 2026-12-13 15:25 (+07:00)
- **Status:** resolved
- **Severity:** low
- **Module / feature:** identity / profile-and-avatar ticket 03
- **Found by:** code-review Standards axis on `feat/profile-and-avatar` (e079c4d...cc31839)
- **Fixed by:** `4b09dbb` refactor(identity): name the Email change writer EmailChangeWriter

## What
architecture.md#naming maps `*Writer` to "The transactional half of an orchestrator/writer pair" and says "The `*Writer` suffix applies to new ones" *(review)*. `EmailChangeService` is the orchestrator: it has no `@Transactional` and does the password check. `identity/internal/service/verification/EmailChangeCodeService.java:25` is its new `@Transactional` writer half (`issue`, `check`, `discard`), but it is named `*Service`.

## Root cause
The class was modelled on the existing `VerificationCodeService`, and existing writers keep their names. The naming table was not re-read for a new class.

## Fix
Renamed to `EmailChangeWriter`. `EmailChangeIT`, `EmailChangeRefusalsIT` and the cleanup ITs cover it.

## Lesson
Copying the shape of a legacy class does not carry over its name. Same family as 20261213-0937-me-read-service-named-view-service.
