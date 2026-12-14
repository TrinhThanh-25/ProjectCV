# persistence.md would still list the Shop's status as `SUSPENDED` after ticket 03

- **Date/time found:** 2026-12-14 16:42 (+07:00)
- **Status:** resolved
- **Severity:** low
- **Module / feature:** shop / seller-shop ticket 03
- **Found by:** ticket-review of `.scratch/seller-shop` on `refactor/module-kind-folders`
- **Fixed by:** `uncommitted` (spec and ticket edits made after the review)

## What
persistence.md#deletion lists the business statuses, including "shop `SUSPENDED`". The seller-shop spec gives the Shop `ACTIVE`/`INACTIVE`, with `SUSPENDED` planned. Ticket 01 changes that list only for the User, and ticket 03 didn't change it, so the standard and the schema would disagree. CLAUDE.md's "Done means" list requires every invalidated document to be updated in the same commit.

## Root cause
The tickets listed the documents tied to the decisions they made, but missed the business-status list in persistence.md.

## Fix
Ticket 03 now changes that line to "shop `ACTIVE`/`INACTIVE` (with `SUSPENDED` planned)".

## Lesson
When a spec changes a status set, grep the standards for each old value.
