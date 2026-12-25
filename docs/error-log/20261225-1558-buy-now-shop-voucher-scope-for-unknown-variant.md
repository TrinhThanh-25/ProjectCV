# The Shop-voucher scope check has no Shop when the Variant is unknown

- **Date/time found:** 2026-12-25 15:58 (+07:00)
- **Status:** resolved
- **Severity:** medium
- **Module / feature:** order / buy-now
- **Found by:** ticket-review of `.scratch/buy-now` on `docs/buy-now`
- **Fixed by:** `uncommitted` docs: resolve the buy-now ticket-review findings

## What
`.scratch/buy-now/spec.md` § `CartApi.buyNow` calls `PromotionApi.requireOfScope(voucherId, shopId)` with the Variant's Shop. It also says an unknown Variant becomes `PRODUCT_UNAVAILABLE`, which leaves no Shop to check a `shopVoucherId` against. The spec doesn't say whether that request answers 422 `ORDER_ITEMS_UNAVAILABLE` or 404 `PROMOTION_VOUCHER_NOT_FOUND`, on checkout or on the quote.

## Root cause
The scope check was added while writing the spec (the 404 decision), after the unknown-Variant rule, and the two were not checked against each other.

## Fix
None yet: the user picks which refusal wins.

## Lesson
A check that depends on a value derived from another input lists what happens when that input is unknown.

## Update 2026-12-25
Resolved by the refusal order: visibility (step 3) comes before voucher scope (step 4), so an unknown Variant with a `shopVoucherId` answers 422 `ORDER_ITEMS_UNAVAILABLE`. Guarded by `BuyNowIT.refusalOrder` and `BuyNowQuoteIT.unknownVariantWithShopVoucherIs422`.
