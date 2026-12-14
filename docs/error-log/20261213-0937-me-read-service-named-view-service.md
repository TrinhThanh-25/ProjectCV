# `UserViewService` is a read use case without the `*QueryService` suffix

- **Date/time found:** 2026-12-13 09:37 (+07:00)
- **Status:** resolved
- **Severity:** low
- **Module / feature:** identity / profile-and-avatar ticket 01
- **Found by:** code-review Standards axis on `feat/profile-and-avatar` (uncommitted change)
- **Fixed by:** uncommitted

## What
architecture.md#naming says a read use case is `*QueryService` and "any other class in `service` is named for what it is, with no invented suffix" *(review)*. The new `identity.internal.service.UserViewService` only reads (`@Transactional(readOnly = true)`), so it broke both halves of the rule.

## Root cause
The class was named after what it returns, and the suffix table was not re-read when it was written.

## Fix
Renamed to `MeQueryService`. `MeIT` and `./mvnw verify` cover its behaviour.

## Lesson
Check a new service's name against the architecture.md naming table before writing it. Same family as error 0039.
