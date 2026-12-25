# The buy-now quote would show a hidden Product or an inactive Shop's Product

- **Date/time found:** 2026-12-25 15:58 (+07:00)
- **Status:** resolved
- **Severity:** high
- **Module / feature:** order / buy-now
- **Found by:** ticket-review of `.scratch/buy-now` on `docs/buy-now`
- **Fixed by:** `uncommitted` docs: resolve the buy-now ticket-review findings

## What
`.scratch/buy-now/spec.md` § Quote endpoint answers 200 with the item's name, slug, option values, image and price whenever the Variant exists, and only flags `PRODUCT_UNAVAILABLE` or `SHOP_UNAVAILABLE`. Story 13 and ticket 02 `BuyNowQuoteIT.unavailableItemIsFlagged` follow it. So any signed-in User who has a Variant ID can read a `HIDDEN` (never published) or `ARCHIVED` Product, or a Product of a deactivated or suspended Shop. That contradicts the spec's own NFR 1 ("shows only public Product facts") and `CONTEXT.md` (**Product**: visible to Buyers only while it is `ACTIVE` and its Shop is active).

## Root cause
The quote copied the Cart's "flag, don't refuse" behaviour (round 2 Q1). The Cart can show such items only because the Buyer added them while they were visible. A quote has no such history.

## Fix
None yet: it needs the user's decision on how the quote answers a Product or Shop that isn't visible.

## Lesson
A read that copies a flagging behaviour from an owned resource (the Cart) must re-check visibility when it serves arbitrary IDs.

## Update 2026-12-25
Resolved by the user's decision: a Variant whose Product isn't `ACTIVE` or whose Shop isn't active is refused like an unknown one, 422 `ORDER_ITEMS_UNAVAILABLE` with no Product data, on the quote as on checkout. The quote flags only the Stock reasons. The spec's NFR 1, stories 13 and 15 and Out of Scope say so, and ticket 02 gains `BuyNowQuoteIT.hiddenProductRevealsNothing` and `BuyNowQuoteIT.inactiveShopRevealsNothing`.
