# New catalog tests use Hamcrest matchers

- **Date/time found:** 2026-12-15 08:40 (+07:00)
- **Status:** resolved
- **Severity:** low
- **Module / feature:** catalog / catalog-and-stock tickets 02-06
- **Found by:** code-review Standards axis on `feat/catalog-and-stock` (`5678cad...HEAD`)
- **Fixed by:** `0998257` fix(catalog): apply the catalog-and-stock review fixes

## What
`SellerProductListIT`, `ProductVariantIT`, `ProductPublishIT` and `SellerProductIT` import `org.hamcrest` (for example `Matchers.contains` in `jsonPath` checks). testing.md: "Assertions use AssertJ only: no Hamcrest matchers, no JUnit `assertEquals`." Older tests use Hamcrest too, but code is not a source of conventions.

## Root cause
The `jsonPath(..., Matchers.x)` pattern was copied from legacy tests.

## Fix
The new catalog tests no longer import `org.hamcrest`. `nullValue()` became `.value((Object) null)`, `contains(...)` became a `length()` check plus one check per index, and `containsString` became an AssertJ `contains` on the extracted `detail`.

## Lesson
A build-time ban on `org.hamcrest` imports in new tests (for example an ArchUnit rule) would make this rule automatic.
