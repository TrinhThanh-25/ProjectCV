# The public shop voucher list cannot resolve a Shop by Slug or know its visibility

- **Date/time found:** 2026-12-24 20:52 (+07:00)
- **Status:** resolved
- **Severity:** high
- **Module / feature:** promotion / vouchers
- **Found by:** ticket-review of `.scratch/vouchers` on `feat/vouchers`
- **Fixed by:** `6de9d91` docs(promotion): fix the vouchers spec and tickets after ticket review

## What
Ticket 03 and story 14 serve `GET /api/v1/shops/{slug}/vouchers` from `promotion`, answering "the same 404 as its Shop page". `promotion`'s only Shop edge is `shop::api`, and `ShopApi` has `sellerShop(owner)` and `shops(ids)` only: no lookup by Slug. The Shop page's visibility rule and its 404 (`STOREFRONT_SHOP_NOT_FOUND`) belong to `storefront`, and ADR-0014 says no module depends on `storefront`. The ticket names no new `ShopApi` method and no 404 code it could throw.

## Root cause
The endpoint was copied from the legacy path shape (`/shops/{shopId}/vouchers`) and switched to a Slug without checking which module can resolve one.

## Fix
`ShopApi.publicShop(slug)` (user decision, 2026-12-24), specified in the spec and ticket 03, guarded by `PublicVoucherListIT.unknownAndInactiveSlugAnswerAlike`.

## Lesson
For every public path parameter, name the module and API method that resolves it.
