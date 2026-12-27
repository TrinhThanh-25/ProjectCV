# variant_option_values.option_value_id foreign key had no index

- **Date/time found:** 2026-12-15 00:20 (+07:00)
- **Status:** resolved
- **Severity:** low
- **Module / feature:** catalog / options, variants and stock
- **Found by:** code-review Standards axis on `feat/catalog-and-stock` (confirmed by reading the migration: the primary key leads with `variant_id`)
- **Fixed by:** uncommitted

## What
`variant_option_values.option_value_id` is a foreign key column with no index, against persistence.md ("Every foreign-key column has an index"). The `ON DELETE RESTRICT` check on `product_option_values` would scan the table.

## Root cause
The other new tables' foreign keys are covered by unique indexes, so the one column that was not was missed.

## Fix
`CREATE INDEX ix_variant_option_values_option_value_id` in the same (unmerged) migration.

## Lesson
List every FK column of a new migration against its indexes before the first run.
