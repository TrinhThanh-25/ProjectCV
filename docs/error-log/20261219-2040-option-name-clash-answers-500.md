# Two Options of one name answered 500 instead of 409

- **Date/time found:** 2026-12-19 20:40 (+07:00)
- **Status:** resolved
- **Severity:** medium
- **Module / feature:** catalog / Options
- **Found by:** failing tests in `.scratch/auth-concurrency-audit/verification-reset-report.md`: `CatalogRulesIT.duplicateOptionName`, `CatalogConcurrencyRaceIT.optionCreatesOfOneName`, `renamingTwoOptionsToOneName` (G9)
- **Fixed by:** uncommitted

## What
`ProductOptionService.create` and `replace` inserted or renamed without checking the name. A name of another case hit the unique index `uk_product_options_product_id_lower_name` and the exception surfaced as `500 INTERNAL_ERROR`. The test expected `409 CATALOG_OPTION_NAME_TAKEN`; that code did not exist.

## Root cause
The unique index was the only guard, and nobody mapped its violation to a domain error. The Product row is already locked in both writes, so a check under it is race-free.

## Fix
Added `CATALOG_OPTION_NAME_TAKEN` (409) and `existsByProductIdAndNameIgnoreCase[AndIdNot]`; both writes check under the Product lock. OpenAPI regenerated. Guarded by the three tests above.

## Lesson
Every unique index a client can hit needs a domain error code and a check under the lock the write already holds.
