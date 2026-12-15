# Option delete answers 409 for an unknown Option on a Product with Variants

- **Date/time found:** 2026-12-15 08:40 (+07:00)
- **Status:** resolved
- **Severity:** medium
- **Module / feature:** catalog / catalog-and-stock ticket 05
- **Found by:** code-review Spec axis on `feat/catalog-and-stock` (`5678cad...HEAD`)
- **Fixed by:** `0998257` fix(catalog): apply the catalog-and-stock review fixes

## What
`ProductOptionService.delete` (`catalog/internal/service/ProductOptionService.java:93-97`) checks `variants.existsByProductId` before it looks up the Option. On a Product that has a Variant, an unknown `optionId`, or one of another Product, returns 409 `CATALOG_OPTIONS_LOCKED`. Spec line 211 says: "An unknown Option or Variant ID under a Product, or one of another Product, is 404 `CATALOG_PRODUCT_NOT_FOUND`. Limit and state checks report against the caller's own Product only." `replace` and `VariantWriter.delete` look the ID up first and are correct.

## Root cause
The state check was written before the lookup, and no test deletes an unknown Option on a Product that has Variants.

## Fix
The Option is now looked up under the locked Product before the Variant check (`ProductOptionService.delete`). `ProductOptionEditIT.unknownOptionOnLockedProductIs404` deletes an unknown and another Product's Option on a Product with a Variant and expects 404 `CATALOG_PRODUCT_NOT_FOUND`. It failed first with 409, then passed.

## Lesson
Look up the child by ID under the locked Product before any state or limit check, so that "not yours" is always answered before "not allowed".
