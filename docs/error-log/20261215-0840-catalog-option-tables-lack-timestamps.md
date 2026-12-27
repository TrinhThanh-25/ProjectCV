# product_options and product_option_values lack created_at and updated_at

- **Date/time found:** 2026-12-15 08:40 (+07:00)
- **Status:** resolved
- **Severity:** low
- **Module / feature:** catalog / catalog-and-stock ticket 03
- **Found by:** code-review Standards axis on `feat/catalog-and-stock` (`5678cad...HEAD`)
- **Fixed by:** `0998257` fix(catalog): apply the catalog-and-stock review fixes

## What
`product_options` and `product_option_values` in `V2026_12_15_0010__create_options_and_variants.sql` have no `created_at` or `updated_at`. persistence.md: "A child row carries `created_at` and `updated_at`." The spec's schema (spec.md:180-181) lists the columns without them, so the spec contradicts the standard, and the conflict was not raised before implementing.

## Root cause
The spec's column list was copied as written and not checked against persistence.md, and the ticket review did not catch the conflict.

## Fix
The user chose to follow the standard. The same new migration adds `created_at` and `updated_at` to `product_option_values` (a child) and the full auditing columns and `version` to `product_options` (now a root, see 20261215-0840-catalog-product-option-repository-for-a-child). `ProductOptionValue` takes them through `AuditingEntityListener`, and the spec's schema lists them. Hibernate schema validation in the ITs guards the mapping.

## Lesson
When a spec lists table columns, check them against persistence.md's required columns during ticket review.
