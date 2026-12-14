# The catalog spec nests the stock endpoint two levels deep

- **Date/time found:** 2026-12-14 21:53 (+07:00)
- **Status:** resolved
- **Severity:** medium
- **Module / feature:** catalog / catalog-and-stock
- **Found by:** ticket-review of `.scratch/catalog-and-stock` on `feat/catalog-and-stock`
- **Fixed by:** `685249e` docs(catalog): apply the catalog-and-stock ticket review fixes

## What
`.scratch/catalog-and-stock/spec.md:167` and :206, and ticket 03 line 18, define `PUT /api/v1/seller/products/{id}/variants/{variantId}/stock`. api.md:15 allows nesting one level deep, for owned sub-resources (`/products/{id}/variants`). `/stock` under a Variant is a second level, and no ADR records the deviation.

## Root cause
The grilling chose a separate stock endpoint (Q17) without checking api.md's nesting rule.

## Fix
The user chose to carry `onHand` in the Variant's own `PUT` (option a). The spec's Option and Variant rules, API contract and story 20–21 tests, and ticket 03, now have no `/stock` path. `VariantStockIT` checks it through the Variant `PUT`.

## Lesson
Walk api.md's URL-space rules against every path in the API contract table before publishing a spec.
