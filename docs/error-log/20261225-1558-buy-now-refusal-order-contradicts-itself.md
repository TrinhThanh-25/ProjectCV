# The buy-now spec gives two different orders for its refusals

- **Date/time found:** 2026-12-25 15:58 (+07:00)
- **Status:** resolved
- **Severity:** medium
- **Module / feature:** order / buy-now
- **Found by:** ticket-review of `.scratch/buy-now` on `docs/buy-now`
- **Fixed by:** `uncommitted` docs: resolve the buy-now ticket-review findings

## What
`.scratch/buy-now/spec.md` § Checkout flow says buy now refuses `ownShop` with 422 `ORDER_OWN_PRODUCT` "before anything else is checked". But the same spec has `CartApi.buyNow` run `requireOfScope` (404 `PROMOTION_VOUCHER_NOT_FOUND`) inside the read that produces `ownShop`. And `CheckoutService.place` checks the verified email (403) before it reads any items. An unverified Seller buying their own Variant with a wrong voucher ID could get any one of 403, 404 or 422, and the two tickets' tests could pin different answers.

## Root cause
The refusal order was never decided as a whole. Each refusal was placed where its code would run.

## Fix
None yet: the spec needs one stated order, which the user decides.

## Lesson
A spec that adds refusals to an existing flow states their order against the refusals the flow already has.

## Update 2026-12-25
Resolved: the spec now states one refusal order for both endpoints (email, own Shop, visibility, voucher scope, Stock, voucher eligibility). `CartApi.buyNow` stops before any voucher work when the Buyer owns the Shop or the Variant isn't visible. Ticket 01 gains `BuyNowIT.refusalOrder`.
