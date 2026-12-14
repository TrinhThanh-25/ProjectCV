# Two P1 stories' independent tests relied on a test built for a P2 story

- **Date/time found:** 2026-12-07 14:55 (+07:00)
- **Status:** resolved
- **Severity:** medium
- **Module / feature:** user / identity-module spec, stories 3 and 4
- **Found by:** ticket-review of `.scratch/identity-module` on `refactor/identity-module`
- **Fixed by:** `uncommitted` (spec and ticket edits made after the review)

## What
The independent tests of P1 stories 3 and 4 said "An ArchUnit test shows …". The only such test, `IdentityBoundariesTest`, is built in ticket 05 for P2 story 6. specs.md#user-stories requires an independent test that works without any lower-priority story built.

## Root cause
The independent tests named the planned guardrail instead of the checks that already exist.

## Fix
The two cells now name `ModularityTest` (allowed dependencies and internal access) and `ArchitectureRulesTest` rule 12 (`shared` depends on nothing). Ticket 03's NFR row names them as well.

## Lesson
For each P1 independent test, check that every test it names exists, or is built, in a P1 ticket.
