# products.category_id foreign key has no index

- **Date/time found:** 2026-12-15 08:40 (+07:00)
- **Status:** resolved
- **Severity:** low
- **Module / feature:** catalog / catalog-and-stock ticket 02
- **Found by:** code-review Standards axis on `feat/catalog-and-stock` (`5678cad...HEAD`)
- **Fixed by:** `0998257` fix(catalog): apply the catalog-and-stock review fixes

## What
`V2026_12_14_2330__create_products.sql` declares `fk_products_category_id` but no `ix_products_category_id`, and no primary key or unique constraint covers `category_id`. persistence.md: "Every foreign-key column has an index (`ix_…`), unless a primary key or unique constraint already covers it." Every other foreign key in the feature's migrations has a covering index.

## Root cause
Same as 20261215-0020-catalog-variant-option-values-fk-unindexed: the rule is review-only and was missed for this column.

## Fix
New migration `V2026_12_15_0900__index_product_category_and_audit_options.sql` adds `ix_products_category_id`, and the spec's schema names it. Flyway and Hibernate validation in every IT guard the migration.

## Lesson
After writing a migration, list its `REFERENCES` and match each to an index. A check in the build would stop this recurring.
