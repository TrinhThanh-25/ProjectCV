# No identity-module ticket renamed the migration folder user to identity

- **Date/time found:** 2026-12-07 14:55 (+07:00)
- **Status:** resolved
- **Severity:** medium
- **Module / feature:** user / identity-module spec, tickets 02 and 04
- **Found by:** ticket-review of `.scratch/identity-module` on `refactor/identity-module`
- **Fixed by:** `uncommitted` (spec and ticket edits made after the review)

## What
The spec's Persistence section renames `db/migration/user` to `identity`, but no ticket did it. Ticket 04 then "moved" the `addresses` migration into `db/migration/user/`, where it already was, and the identity migrations would have stayed in the `user` folder.

## Root cause
A spec decision was not traced to a ticket item.

## Fix
Ticket 02 now moves the folder with `git mv`, and ticket 04 moves `V2026_12_01_1100__create_addresses.sql` from `identity/` into a new `user/` folder. `OneSchemaIT` checks the migration order.

## Lesson
Walk every Implementation Decisions bullet and name the ticket item that carries it out.
