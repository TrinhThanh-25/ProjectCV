# architecture.md still says catalog Products are always HIDDEN

- **Date/time found:** 2026-12-15 08:40 (+07:00)
- **Status:** resolved
- **Severity:** low
- **Module / feature:** catalog / catalog-and-stock tickets 04, 06
- **Found by:** code-review Standards axis on `feat/catalog-and-stock` (`5678cad...HEAD`)
- **Fixed by:** `0998257` fix(catalog): apply the catalog-and-stock review fixes

## What
`docs/standards/architecture.md:26`, the catalog row, still says Products are "always `HIDDEN` for now" and lists "Planned: product status actions and first publication time". Commits `e1bb49f` (publish) and `e3b2919` (hide and archive) built both and did not touch architecture.md. CLAUDE.md: every document the change invalidates is updated in the same commit.

## Root cause
The module table was updated for ticket 03 (Options, Variants, stock) but not for the status tickets.

## Fix
The catalog row in architecture.md now lists publish, hide, archive, the first publication time and the list filters, and the Planned item is removed.

## Lesson
For every ticket that builds something listed as Planned in a standard, grep the standards for that item before committing.
