# Ticket 03 counted moved tests instead of listing them, and the count was wrong

- **Date/time found:** 2026-12-07 14:55 (+07:00)
- **Status:** resolved
- **Severity:** low
- **Module / feature:** user / identity-module spec, ticket 03
- **Found by:** ticket-review of `.scratch/identity-module` on `refactor/identity-module`
- **Fixed by:** `uncommitted` (spec and ticket edits made after the review)

## What
The spec's Testing Decisions say a ticket lists every test class that changes package. Ticket 03 said "the 14 platform tests that use JWT internals" without names. Nine test classes use JWT internals. `SecurityFilterChainIT` and `ProblemDetailsAdviceTest` stay in `platform` but import types that move, and `SecurityFilterChainIT` uses `AccessTokenApi`, which becomes internal.

## Root cause
The count came from a rough search and was not checked against the files.

## Fix
Ticket 03 now names the 9 moved classes with their target packages, the 2 that stay and how their imports change, and the `testsupport` helpers to update.

## Lesson
A ticket lists moved tests by name, taken from a search of the imports, never as a count.
