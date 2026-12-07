# The approved addresses cascade was not written into persistence.md

- **Date/time found:** 2026-12-07 14:55 (+07:00)
- **Status:** resolved
- **Severity:** medium
- **Module / feature:** user / identity-module spec, ticket 01
- **Found by:** ticket-review of `.scratch/identity-module` on `refactor/identity-module`
- **Fixed by:** `uncommitted` (spec and ticket edits made after the review)

## What
The spec keeps `addresses.user_id → users ON DELETE CASCADE` (user decision, 2026-12-07) while ticket 01 writes "cross-module writes … prohibited" into `persistence.md`. No ticket recorded the cascade as an approved exception, so the standard and the schema would disagree.

## Root cause
The decision was recorded in the spec's NFR table only, which freezes when the feature closes.

## Fix
Ticket 01's `persistence.md` item now records the cascade in the table ownership map as the one approved cross-module cascade, with ADR-0034 as the reason, and says any other needs its own approval. `AddressCascadeIT` (ticket 04) tests the behaviour.

## Lesson
A decision that makes an exception to a standard is written into the standard, not only into the spec.
