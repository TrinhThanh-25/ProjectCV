# Buy now

Status: ready-for-agent
Agreed with the user (2026-12-25) over two rounds of grilling (every recommendation accepted), plus one question settled while writing the spec. The ticket-review findings F-01 to F-05 were applied the same day.

Settled while writing the spec:
- **Voucher IDs from the request are scope-checked first** (user decision, 2026-12-25). `PromotionApi.quote` trusts its voucher IDs, because the Cart checked each one when it was applied. Buy now's IDs come straight from the request. So an unknown voucher, a Platform voucher sent as `shopVoucherId`, another Shop's voucher, or a Shop voucher sent as `platformVoucherId` answers 404 `PROMOTION_VOUCHER_NOT_FOUND` on both endpoints, the same answer Cart apply gives. A real voucher of the right scope that doesn't qualify is still a flag on the quote and 422 `ORDER_VOUCHER_INELIGIBLE` on checkout.
- **A Variant the Buyer can't see is refused, never shown** (ticket-review F-01, user decision 2026-12-25). An unknown Variant, a Product that isn't `ACTIVE`, or a Shop that isn't active answers 422 `ORDER_ITEMS_UNAVAILABLE` (reason `PRODUCT_UNAVAILABLE` or `SHOP_UNAVAILABLE`) on the quote as on checkout, with no Product data. The quote flags only the Stock reasons.
- **One refusal order** (ticket-review F-02 and F-03, 2026-12-25), on both endpoints:
  1. a verified email (403 `IDENTITY_EMAIL_NOT_VERIFIED`, checkout only);
  2. the Buyer's own Shop (422 `ORDER_OWN_PRODUCT`);
  3. an unknown Variant, or a Product or Shop that isn't visible (422 `ORDER_ITEMS_UNAVAILABLE`), so an unknown Variant with a `shopVoucherId` is 422, never 404;
  4. voucher scope (404 `PROMOTION_VOUCHER_NOT_FOUND`);
  5. the Stock reasons `OUT_OF_STOCK` and `EXCEEDS_STOCK` (422 `ORDER_ITEMS_UNAVAILABLE` on checkout, a flag on the quote);
  6. voucher eligibility (422 `ORDER_VOUCHER_INELIGIBLE` on checkout, a flag on the quote).
- **Own-shop check:** `cart` can't throw an `ORDER_` code, so `CartApi` reports that the Buyer owns the Variant's Shop, and `order` refuses with `ORDER_OWN_PRODUCT`.

## Problem Statement

A Buyer who has made up their mind on one Product still has to add it to the Cart, open the Cart, deselect everything else they keep there, and check out. Their Cart is disturbed for a purchase that never needed it. Legacy showed a buy-now button on the Product page that did nothing.

## Solution

Checkout gains a second path. The Buyer sends one Variant and a quantity, optionally with a Shop voucher of that Variant's Shop and a Platform voucher from their wallet. They get one Checkout with one Order, paid cash on delivery, and their Cart stays exactly as it was. Before placing, they can ask for a quote of the same purchase: the line, the discounts, the shipping fee and the total, with the reasons when the item or a voucher doesn't qualify, and the vouchers they could use.

Everything else is the cart path's: the verified-email gate, the required `Idempotency-Key`, the rate limit, the Address copy, the Reservation, the Redemptions, the Payment and the Order emails. The purchasability rules and the voucher quote come from the same code that answers `GET /me/cart`, so the two paths can never disagree.

## User Stories

### Buyer: buy now

| Stories | Priority | Independent test |
|---|---|---|
| 1–6 | P1 | Each story's own request to `POST /api/v1/me/checkouts` with a `buyNow` body, checked by the response and later `GET`s. |

1. [P1] As a Buyer, I want to buy one Variant in a chosen quantity straight from its Product page, cash on delivery, to one of my Addresses, so that I don't need the Cart for a single purchase.
   - Independent test: a checkout with `buyNow` answers 201 with one Checkout holding one Order of that Variant and quantity, and `GET /me/orders` shows it.
2. [P1] As a Buyer, I want my Cart left exactly as it was when I buy now, even when the same Variant is in it, so that buying one thing doesn't disturb what I'm keeping for later.
   - Independent test: with the same Variant selected in the Cart and a Shop voucher applied there, buy now, then `GET /me/cart` shows the same items, quantities, selection and vouchers.
3. [P1] As a Buyer, I want to be told why a Variant can't be bought now (unknown, Product hidden, Shop deactivated, out of stock, or not enough Stock for my quantity), with nothing placed, so that I can change my choice.
   - Independent test: each case answers 422 `ORDER_ITEMS_UNAVAILABLE` with `items[{variantId, reason}]`, and no Order, Reservation or Stock change follows.
4. [P1] As a Seller, I can't buy my own Shop's Variant, so that a Shop never orders from itself.
   - Independent test: the Shop's owner buys now one of its Variants and gets 422 `ORDER_OWN_PRODUCT`.
5. [P1] As a Buyer, I want a retried buy-now request to answer the first Checkout and never place a second, so that a lost response doesn't buy twice.
   - Independent test: the same request with the same `Idempotency-Key` twice answers the same Checkout, and there is one Order.
6. [P1] As a Buyer, I get the same gates as the cart path: a verified email, one of my own Addresses, and the shared per-User checkout rate limit.
   - Independent test: an unverified Buyer gets 403 `IDENTITY_EMAIL_NOT_VERIFIED`, another User's Address gets 422 `ORDER_ADDRESS_NOT_FOUND`, and buy-now requests count toward the same 429 as cart checkouts.

### Buyer: buy now with vouchers

| Stories | Priority | Independent test |
|---|---|---|
| 7–11 | P2 | A buy-now checkout with voucher IDs, checked by the response, the Order detail, the wallet and `GET /me/cart`. |

7. [P2] As a Buyer, I want to use one of the Variant's Shop's vouchers when I buy now, so that I get the Shop's discount.
   - Independent test: the Order carries the shop discount and voucher code, and its payable is merchandise − discount + shipping.
8. [P2] As a Buyer, I want to use a Platform voucher from my wallet when I buy now, so that I get the platform discount.
   - Independent test: the Order carries the whole Platform discount, and the voucher leaves `GET /me/voucher-wallet`.
9. [P2] As a Buyer, I want to be told when a voucher I chose doesn't qualify (below minimum spend, expired, used up, already used by me, not in my wallet), with nothing placed.
   - Independent test: each case answers 422 `ORDER_VOUCHER_INELIGIBLE` with `voucherId` and `reason`, and nothing is written.
10. [P2] As a Buyer, I get 404 for a voucher ID that doesn't exist or doesn't fit where I put it, so that a wrong ID is never priced.
    - Independent test: an unknown ID, a Platform voucher as `shopVoucherId`, another Shop's voucher, and a Shop voucher as `platformVoucherId` each answer 404 `PROMOTION_VOUCHER_NOT_FOUND`.
11. [P2] As a Buyer, I want a Platform voucher that is also applied in my Cart to stay there after I use it on buy now, flagged as no longer usable, so that the Cart never changes behind my back.
    - Independent test: after buy now redeems it, `GET /me/cart` still shows the voucher applied, not applicable, with the reason `PROMOTION_ALREADY_REDEEMED`.

### Buyer: buy-now quote

| Stories | Priority | Independent test |
|---|---|---|
| 12–15 | P2 | `GET /api/v1/me/checkouts/buy-now-quote` with the story's parameters, checked by the response. |

12. [P2] As a Buyer, I want to see the line total, the discounts, the shipping fee and the total I'll pay before I buy now, so that I never pay an amount I didn't see.
    - Independent test: the quote's amounts equal the amounts of the buy-now checkout placed right after with the same parameters.
13. [P2] As a Buyer, I want the quote to show why the item or a voucher doesn't qualify instead of refusing, so that I can fix my choice on the same screen.
    - Independent test: an out-of-stock Variant answers 200 with `purchasable: false` and its reason; a voucher below minimum spend answers 200 with `applicable: false` and its reason. A Product or Shop that isn't visible is refused instead (story 15).
14. [P2] As a Buyer, I want the quote to list the Shop's vouchers and my wallet with what each would save, so that I can pick the best one.
    - Independent test: the quote lists the Shop's active vouchers and the wallet's vouchers, each with its savings or reason.
15. [P2] As a Buyer, I get a refusal only when there is nothing to quote: my own Shop's Variant, an unknown Variant, a Product or Shop that isn't visible, or a voucher ID that doesn't exist or doesn't fit.
    - Independent test: 422 `ORDER_OWN_PRODUCT`; 422 `ORDER_ITEMS_UNAVAILABLE` with no Product data for an unknown Variant, a hidden Product and an inactive Shop; and 404 `PROMOTION_VOUCHER_NOT_FOUND`.

## Non-Functional Requirements

| # | Area | Requirement | How it is checked |
|---|---|---|---|
| 1 | Security | Both endpoints are under `/api/v1/me/**` and need a signed-in User (401). Checkout needs a verified email (403). The quote does not: it writes nothing and shows only public Product facts and the caller's own wallet. A Variant whose Product or Shop isn't visible reveals nothing on either endpoint: the refusal carries only `variantId` and the reason. | `SecuredEndpointsIT` (automatic); `BuyNowIT.unverifiedEmailIs403`; `BuyNowQuoteIT.unverifiedEmailMayQuote`, `BuyNowQuoteIT.hiddenProductRevealsNothing`, `BuyNowQuoteIT.inactiveShopRevealsNothing`. |
| 2 | Security | A voucher ID from the request is checked for existence and scope before anything is priced or redeemed (404 `PROMOTION_VOUCHER_NOT_FOUND`, the same body for every case). | `BuyNowVoucherIT.wrongScopeVoucherIs404`; `BuyNowQuoteIT.wrongScopeVoucherIs404`. |
| 3 | Limits | `quantity` ≥ 1, with no other cap than the available Stock: a larger quantity is the `EXCEEDS_STOCK` reason, never capped. Checkout shares the `checkout-user` limit (10 per minute per User, taken before the key is claimed) and the `checkout` idempotency scope: one key reused with a different body answers 422 `IDEMPOTENCY_KEY_PAYLOAD_MISMATCH`. The quote has no rate limit and no key. | `BuyNowIT.quantityBelowOneIs400`, `BuyNowIT.quantityAboveStockIsRefused`; `CheckoutRateLimitIT.buyNowCountsTowardTheSameLimit`; `BuyNowIdempotencyIT`. |
| 4 | Money | The Order's payable is merchandise − shop discount − Platform discount + shipping fee, the same rule and database check as the cart path. The quote's amounts are computed by the same code as the checkout's, so they are equal for the same state. | `BuyNowVoucherIT`; `BuyNowQuoteIT.amountsMatchTheCheckout`. |
| 5 | Concurrency | More buy-now Buyers than units never oversell. One Buyer's buy-now and cart checkout racing with the same Platform voucher end with one Redemption, the other refused with 422, and no deadlock. Buy now takes no User row lock, so its lock order is a subset of the cart path's: the Platform voucher, the Shop voucher, then Stock by Variant ID. | `BuyNowRaceIT` (required test: contended write path). |
| 6 | Consistency | Buy now runs in checkout's single local transaction (ADR-0007). A refusal leaves no Checkout, Order, Reservation, Redemption, Payment or idempotency key, and no Cart change. | `BuyNowIT.refusalLeavesNothing`; `BuyNowVoucherIT.ineligibleVoucherLeavesNothing`. |
| 7 | Performance | The quote is built in a fixed number of queries, whatever the number of the Shop's vouchers or wallet entries. Checkout's statements stay those of a one-item cart checkout. | `BuyNowQuoteIT.queryCountIsFixed` (`QueryCounter`, required test: heavy read endpoint). |
| 8 | Retention | None new. | — |
| 9 | Observability | None new: buy now logs the cart path's INFO lines (the Checkout, each Redemption). | Review. |

## Implementation Decisions

### Modules and edges

No new module and no new edge. `order` keeps calling `cart::api` for what can be bought and `promotion::api` for vouchers. `cart` keeps the purchasability rules and the quote call.

### Request

`POST /api/v1/me/checkouts` (unchanged path, required `Idempotency-Key`):

```json
{
  "addressId": "…",
  "paymentMethod": "COD",
  "buyNow": { "variantId": "…", "quantity": 2, "shopVoucherId": "…", "platformVoucherId": "…" }
}
```

- `buyNow` absent: the cart path, unchanged.
- `buyNow` present: `variantId` and `quantity` (≥ 1) are required, and the two voucher IDs are optional. The Cart's applied vouchers are never read on this path.
- The response is the cart path's 201 `CheckoutResponse`.

### `CartApi.buyNow`

`BuyNowBasket buyNow(UserId buyer, UUID variantId, int quantity, @Nullable UUID shopVoucherId, @Nullable UUID platformVoucherId)`:
- Joins the caller's transaction and fails without one (read-only for the quote). Writes nothing and locks nothing: no `cart_items` or `carts` row, no User row.
- Reads the Variant, its Shop and the available Stock the way `CartQueryService` does, and decides the unavailable reason with the same `reasonOf`. An unknown Variant is `PRODUCT_UNAVAILABLE`.
- Stops there, with no voucher check and no quote, when the Buyer owns the Shop, the Variant is unknown, or the reason is `PRODUCT_UNAVAILABLE` or `SHOP_UNAVAILABLE` (steps 2–3 of the refusal order).
- Otherwise calls `PromotionApi.requireOfScope` for each voucher ID given, then `PromotionApi.quote` on a one-Shop `Basket` with the item's line total (zero when it can't be bought).
- Returns `BuyNowBasket(CheckoutCart cart, boolean ownShop, int availableQuantity, ShopView shop, List<Offer> shopOffers, List<Offer> wallet)`. `cart` holds the one item and the vouchers' `Applied`; the rest serves the quote. Checkout uses `cart`, so `CheckoutService` places a buy-now Checkout through the same code as a cart one.

`CheckoutItem.cartItemId` becomes nullable: it is null on buy now. `UnavailableItem` gains `variantId`, so `ORDER_ITEMS_UNAVAILABLE` lists `items[{cartItemId, variantId, reason}]` on both paths, with `cartItemId` null on buy now. That is an additive change to the cart path's error body.

### `PromotionApi.requireOfScope`

`void requireOfScope(UUID voucherId, @Nullable ShopId shopId)`: the scope half of `checkApplicable`, with no eligibility check. With a `shopId`, the voucher must be that Shop's Shop voucher; without one, a Platform voucher. Otherwise `ResourceNotFoundException` with `PROMOTION_VOUCHER_NOT_FOUND`. A read that takes no lock. `checkApplicable` calls it, so the rule lives once.

### Checkout flow

`CheckoutService` splits where it reads its items: the cart path calls `CartApi.selectedForCheckout`, and buy now calls `CartApi.buyNow`. The refusals follow the one order at the top of this spec. Then:
- buy now refuses `ownShop` with 422 `ORDER_OWN_PRODUCT` right after the read;
- everything after that is shared: the unavailable check, the voucher check (`ORDER_VOUCHER_INELIGIBLE`), the Address, the Checkout and its one Order, the split, `redeem`, `reserve` and the Payment;
- buy now skips `CartApi.remove`;
- `OrderPlacedEvent` is published as on the cart path.

### Quote endpoint

`GET /api/v1/me/checkouts/buy-now-quote?variantId=&quantity=&shopVoucherId=&platformVoucherId=`, in `order`'s `CheckoutController`, read-only. `variantId` and `quantity` (≥ 1) are required. 200 with:

- `item`: `variantId`, `productId`, `productName`, `productSlug`, `optionValues`, `image`, `unitPrice`, `quantity`, `availableQuantity`, `lineTotal`, `purchasable`, `unavailableReason`.
- `shop`: `id`, `name`, `slug`.
- `shopVoucher` and `platformVoucher`: the chosen vouchers as the Cart shows them (`voucherId`, `code`, `title`, `applicable`, `reason`, `savings`), or null.
- `shopVouchers` and `wallet`: the Shop's offers and the Buyer's wallet, each with `savings` or `reason`.
- `merchandiseTotal`, `shopDiscount`, `platformDiscount`, `shippingFee`, `payableTotal`. When the item can't be bought, the merchandise and both discounts are 0 and `payableTotal` is 0, as the Cart's totals count only purchasable items.

The refusals, in the order at the top of this spec, are 422 `ORDER_OWN_PRODUCT`, 422 `ORDER_ITEMS_UNAVAILABLE` (an unknown Variant, or a Product or Shop that isn't visible, with no Product data) and 404 `PROMOTION_VOUCHER_NOT_FOUND`.

### Error codes

- New: `ORDER_OWN_PRODUCT` (422, "You cannot buy from your own Shop.").
- Reused: `ORDER_ITEMS_UNAVAILABLE`, `ORDER_VOUCHER_INELIGIBLE`, `ORDER_ADDRESS_NOT_FOUND`, `IDENTITY_EMAIL_NOT_VERIFIED`, `INVENTORY_INSUFFICIENT_STOCK`, `PROMOTION_VOUCHER_NOT_FOUND`, `IDEMPOTENCY_KEY_PAYLOAD_MISMATCH`, `RATE_LIMITED`, `VALIDATION_FAILED`.

### Schema

None. No column records which path a Checkout came from (grilling Q8).

### Documents to update

- architecture.md: the `order` row gains buy now and the quote endpoint, the `cart` row gains `CartApi.buyNow` (no lock), and the `promotion` row gains `requireOfScope`.
- transactions.md § Checkout: the buy-now path (its read, no Cart removal).
- concurrency.md § Vouchers: buy now's lock order without the User row.
- security.md § Abuse protection: the checkout limit covers both paths.
- `CONTEXT.md` gained **Buy now** in the same commit as this spec.
- The committed OpenAPI spec is regenerated.

## Testing Decisions

A good test drives the public HTTP API and asserts responses and later reads. It never asserts which repository or class ran, and never sets up state through SQL. Setup uses the existing supports: `AuthSupport`, `SellerSupport`, `CatalogSupport` (Products and Stock), `CartSupport` (a Cart to prove it's untouched), `VoucherSupport` and `OrderSupport`. `OrderSupport` gains a buy-now helper.

### Seams

1. **The HTTP API in `*IT` classes.** This is the only seam. `CartApi.buyNow` and `PromotionApi.requireOfScope` get no tests of their own: every case runs through the two endpoints. Races use `RaceSupport.raceAll`.

`ModularityTest` confirms that no edge was added.

### Test classes

| Class | Covers |
|---|---|
| `BuyNowIT` | stories 1–4 and 6; validation; refusal leaves nothing |
| `BuyNowIdempotencyIT` | story 5; NFR 3: replay, and one key reused with a cart body |
| `CheckoutRateLimitIT` (gains a method) | story 6, NFR 3: buy now counts toward the same limit |
| `BuyNowVoucherIT` | stories 7–11 |
| `BuyNowRaceIT` | NFR 5: last units; one Buyer's buy-now against their cart checkout with the same Platform voucher |
| `BuyNowQuoteIT` | stories 12–15; NFR 1, 2, 7 |

### Prior art

- `CheckoutIT`: a refusal that leaves nothing behind; the unverified-email gate.
- `CheckoutVoucherIT`: discounts on the Order, ineligible-voucher refusals.
- `CheckoutStockRaceIT`, `RedemptionRaceIT`: races on Stock and voucher uses.
- `CheckoutIdempotencyIT`: required-key replay.
- `CartViewIT`, `CartVoucherIT`: `QueryCounter` guards and the quote's flags.

## Out of Scope

- **MoMo on buy now:** `momo-payment` (step 14). The shared `paymentMethod` field brings it to both paths with no buy-now work.
- **Several Variants in one buy now:** rejected. That is what the Cart is for.
- **A separate endpoint for buy-now checkout:** rejected. Backend-rebuild ticket 10 settled one checkout endpoint.
- **Building the item in `order`** (calling `catalog`, `inventory` and `shop` directly): rejected. It needs new edges and a second copy of the purchasability rules (grilling Q3).
- **The `CART_*` codes, or one `ORDER_*` code per reason:** rejected for one `ORDER_ITEMS_UNAVAILABLE` with a reason (grilling Q4).
- **Removing a voucher from the Cart when buy now redeems it:** rejected. The vouchers spec rejected automatic removal, and the Cart is never touched.
- **A `source` column on Checkout:** rejected until something reads it (grilling Q8).
- **Refusing on the quote when the item or a voucher doesn't qualify:** rejected for flags, as `GET /me/cart` shows them (round 2 Q1).
- **Showing a hidden Product or an inactive Shop's Product on the quote:** rejected. It would reveal what Buyers can't see (ticket-review F-01).
- **A rate limit or key on the quote:** rejected. It writes nothing, like `GET /me/cart`.

## Issues

Tickets are in `issues/`, one file each, carrying their Requirements → tests table and their Contended writes line (specs.md#tickets).

| # | Ticket | Blocked by | Stories | Contended writes |
|---|---|---|---|---|
| [01](issues/01-buy-now-checkout.md) | Buy-now checkout (`CartApi.buyNow`, `requireOfScope`, `ORDER_OWN_PRODUCT`) | none | 1–11 | last units; buy now against cart checkout on one Platform voucher (`BuyNowRaceIT`) |
| [02](issues/02-buy-now-quote.md) | Buy-now quote | 01 | 12–15 | none: read only |

Ticket 01 covers every P1 story before any P2 story is built. It also carries the voucher stories (P2), because once `CartApi.buyNow` returns a `CheckoutCart` they take a few lines (round 2 Q4).

## Further Notes

- **Roadmap position:** step 19, between `google-sign-in` and `keyword-search`. It was planned early, before `momo-payment`, because it needs only vouchers (round 2 Q1).
- **Branch:** spec on `docs/buy-now`, cut from `feat/marketplace-foundation` (user decision, 2026-12-25). Implementation uses the integration branch `feat/buy-now`, cut from the same base.
- **No ADR:** every choice is reversible and follows existing patterns.
