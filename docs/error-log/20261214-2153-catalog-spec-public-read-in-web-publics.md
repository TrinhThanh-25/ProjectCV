# The catalog spec puts the public Category read in a `web.publics` package

- **Date/time found:** 2026-12-14 21:53 (+07:00)
- **Status:** resolved
- **Severity:** medium
- **Module / feature:** catalog / catalog-and-stock
- **Found by:** ticket-review of `.scratch/catalog-and-stock` on `feat/catalog-and-stock`
- **Fixed by:** `685249e` docs(catalog): apply the catalog-and-stock ticket review fixes

## What
`.scratch/catalog-and-stock/spec.md:138` places `GET /api/v1/categories` in `web.publics`. architecture.md:72 says signed-out and public endpoints go in `web.buyer`, and :63 lists only `web.buyer`, `web.seller` and `web.admin`. `ArchitectureRulesTest.webClassesLiveInTheirFolder` would reject the package.

## Root cause
The spec named a package for "public" without checking the audience list in architecture.md.

## Fix
The spec now places the Category tree controller in `web.buyer`, and ticket 01 has a checkbox for it. `ArchitectureRulesTest.webClassesLiveInTheirFolder` guards it once built.

## Lesson
Take package names from architecture.md's module-structure table, never from the audience's name.
