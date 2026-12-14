# The spec named the Shop name's unique index `ux_shops_lower_name`, against the naming rule

- **Date/time found:** 2026-12-14 16:42 (+07:00)
- **Status:** resolved
- **Severity:** low
- **Module / feature:** shop / seller-shop spec, Schema
- **Found by:** ticket-review of `.scratch/seller-shop` on `refactor/module-kind-folders`
- **Fixed by:** `uncommitted` (spec and ticket edits made after the review)

## What
persistence.md says constraint names start with `pk_`, `fk_`, `uk_`, `ix_` or `ck_`. The spec named the unique index on `lower(name)` `ux_shops_lower_name`, and gave no name to the foreign key on `owner_id`.

## Root cause
A common prefix for unique indexes was used from memory, not from persistence.md.

## Fix
The spec now names it `uk_shops_lower_name` and adds `fk_shops_owner_id`. Ticket 03 lists every constraint name.

## Lesson
Take constraint names in a spec from persistence.md's prefix list.
