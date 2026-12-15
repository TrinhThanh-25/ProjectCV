# Catalog tests assert less than spec stories 4, 5, 11, 12, 38, 39 and the Variant Image NFR require

- **Date/time found:** 2026-12-15 08:40 (+07:00)
- **Status:** resolved
- **Severity:** low
- **Module / feature:** catalog / catalog-and-stock tickets 02-06
- **Found by:** code-review Spec axis on `feat/catalog-and-stock` (`5678cad...HEAD`)
- **Fixed by:** `0998257` fix(catalog): apply the catalog-and-stock review fixes

## What
- Story 12: "A verified User without `SELLER` gets 403 on every `/api/v1/seller/products/**` endpoint." `SellerProductIT.buyerWithoutSellerIs403` (~line 283) covers POST, list, GET and PUT only. Options, Variants, publish, hide and archive have no 403 test.
- Story 11: "404 `SHOP_NOT_FOUND` on `POST` and on the list." `sellerWithoutShopGetsShopNotFound` (~line 265) never calls the list.
- Story 38: "`POST`, `PUT` and a Variant create return 2xx." `ProductStatusIT.inactiveShopCanEditButNotPublish` (~line 165) checks only PUT.
- Story 39: "Publish, deactivate the Shop, reactivate it: ACTIVE throughout." `shopDeactivationLeavesProductsActive` (~line 184) never reactivates.
- Stories 4 and 5: "...and nothing is stored." `unknownOrNonLeafCategoryIs422` (~line 127) and `invalidInputIsRejectedAtEachBoundary` (~line 146) never assert that nothing was stored.
- NFR: a Variant Image is refused when "unknown, another User's or `PENDING`". `ProductVariantIT.unusableVariantImageIs422` (~line 121) has no `PENDING` case.

## Root cause
The tests were named in the requirements → tests tables, but each one asserts only part of its story's sentence.

## Fix
`SellerProductIT.buyerWithoutSellerIs403` now covers publish, hide, archive and every Option and Variant endpoint. `sellerWithoutShopGetsShopNotFound` calls the list. `unknownOrNonLeafCategoryIs422` and `invalidInputIsRejectedAtEachBoundary` check that the list still holds only the original, unchanged Product. `ProductStatusIT.inactiveShopCanEditButNotPublish` creates a Variant, and `shopDeactivationLeavesProductsActive` reactivates the Shop. `ProductVariantIT.unusableVariantImageIs422` has a `PENDING` Image.

## Lesson
Same lesson as 20261214-1942-shop-tests-miss-spec-assertions: read each story clause by clause against its test before ticking it.
