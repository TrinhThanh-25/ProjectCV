# Vouchers

Status: ready-for-agent
Agreed with the user (2026-12-24) over three rounds of grilling (Q1–Q21, every recommendation accepted, log: [grilling-log.md](grilling-log.md)). The test seams were confirmed (2026-12-24).

Settled while writing the spec:
- **One quote, two callers.** `PromotionApi.quote` computes eligibility, savings and the Platform discount share. `GET /me/cart` and checkout (through `CartApi`) both use it, so the cart's numbers and the Order's numbers can never drift apart. This follows order-lifecycle's "`CartApi` decides purchasability".
- **The validity window is required.** Both ends must be set. "Upcoming", the end-date order and Claim's "active or upcoming" all need them.
- **Locked terms and deactivated vouchers get their own codes.**
  - Editing a locked field answers 409 `PROMOTION_TERMS_LOCKED`.
  - Editing a deactivated voucher answers 409 `PROMOTION_VOUCHER_DEACTIVATED`.
  - A usage limit below the count used answers 422 `PROMOTION_USAGE_LIMIT_BELOW_USED`.
  - Applying a shop voucher for a Shop with no item in the Cart answers 422 `CART_SHOP_NOT_IN_CART`.
- **`ShopApi.publicShop(slug)`** (ticket-review F-03, user decision 2026-12-24): `shop` answers the Shop for a Slug only when it is `ACTIVE`, the same rule the Shop page uses. Otherwise it throws `SHOP_NOT_FOUND`. `promotion` can't read `storefront` (ADR-0014).
- **Edit is a full `PUT`** (ticket-review F-01, 2026-12-24): api.md allows no `PATCH`. The body holds every editable field. After the first Redemption, a locked field is refused only when its value changes, so re-sending the same values succeeds.
- **The optional `Idempotency-Key` is for voucher create only** (ticket-review F-02, user decision 2026-12-24). Edit, deactivate, Cart apply and remove, and Claim are naturally idempotent and take no key: their repeats are tested directly (NFR 9). Ticket 01 narrows concurrency.md § Duplicate delivery to match. The existing `@Idempotent` Cart writes keep their key.
- **Status codes** (ticket-review F-06, user decision 2026-12-24):
  - A new Claim answers 201 and a repeated one 200, per api.md.
  - The voucher `DELETE`s answer 200 with the recomputed Cart. That deviates from api.md § Methods (a delete returns 204). The reason: like apply, the client needs the recalculated Cart at once, without a follow-up `GET /me/cart`.
- **Redemptions are hard-deleted on release** (ticket-review F-10, user decision 2026-12-24). A released Redemption has no business meaning left, since the Order keeps its amounts and voucher codes. Deleting it frees the unique `(voucher_id, user_id)` for reuse without a partial index.
- **The checkout row serialises the platform release.** Releasing the platform voucher when the last Order is cancelled locks the Checkout row first. Two cancels of one Checkout's Orders therefore release it exactly once.

Dispositions: [Decide the fate of cart and voucher features](../backend-rebuild/issues/09-dispose-cart-and-vouchers.md). Planning boundary: [backend-rebuild ticket 18](../backend-rebuild/issues/18-define-feature-planning-boundaries.md) (voucher scopes, OD-12; the platform voucher's share on cancel).
Extends: [cart](../cart/spec.md) and [order-lifecycle](../order-lifecycle/spec.md).
Rules: [architecture.md](../../docs/standards/architecture.md), [api.md](../../docs/standards/api.md), [persistence.md](../../docs/standards/persistence.md), [concurrency.md](../../docs/standards/concurrency.md), [transactions.md](../../docs/standards/transactions.md), [security.md](../../docs/standards/security.md), [ADR-0003](../../docs/adr/0003-per-shop-orders-under-one-checkout.md), [ADR-0007](../../docs/adr/0007-single-local-transaction-for-checkout.md), [ADR-0008](../../docs/adr/0008-database-enforced-concurrency-control.md), [ADR-0019](../../docs/adr/0019-error-code-is-the-problem-identity.md), [ADR-0029](../../docs/adr/0029-conditional-updates-carry-their-guard.md), [ADR-0037](../../docs/adr/0037-module-edges-declared-in-code.md), [ADR-0041](../../docs/adr/0041-one-shop-per-seller-without-a-members-table.md).
Terms: [CONTEXT.md](../../CONTEXT.md): **Voucher**, **Platform voucher**, **Shop voucher**, **Voucher wallet**, **Claim**, **Redemption**, **Platform discount share**, **Checkout**, **Order**, **Cancellation**, **Checkout expiry**, **Cart item**, **Buyer**, **Seller**, **Shop**, **Admin**.

## Problem Statement

The marketplace has no discounts. An Admin can't run a platform-wide promotion or hand out a private code. A Seller can't offer a discount to bring buyers to their Shop. A Buyer pays full price, with no way to save and no way to see what a voucher would save them before they check out.

Legacy had vouchers, with several defects:
- Nothing could create them.
- Per-user allocations were never granted.
- An ineligible voucher was accepted silently with a 200.
- The savings were sorted inside list endpoints that had to read the caller's cart.

## Solution

Admins create **platform vouchers**, and Sellers create **shop vouchers** for their own Shop. Each voucher is a fixed amount or a percentage, with a minimum spend, an optional maximum discount, an optional usage limit and a validity window.
- A platform voucher is either **global**, which is in every Buyer's **Voucher wallet** automatically, or **code-only**, which a Buyer adds to their wallet by **Claiming** its code.
- Shop vouchers are public and listed on each Shop.

In the Cart, a Buyer can apply:
- one platform voucher from their wallet;
- one shop voucher per Shop.

The Cart shows, for its selected items:
- which vouchers apply and what each would save;
- the applied ones, with their savings;
- the totals after discount.

A voucher that stops qualifying stays applied, flagged with the reason. Checkout refuses to go ahead while it's applied.

At checkout:
- Each Shop's Order takes its shop discount first.
- The platform discount is then computed on what remains across all Orders. It is split into one Platform discount share per Order.
- Shipping is never discounted.
- Each use is recorded as a **Redemption**. A voucher can be used once per Buyer, and never beyond its usage limit.

Usage comes back when a purchase doesn't happen:
- Cancelling an Order frees its shop voucher.
- The platform voucher comes back only when every Order of the Checkout is cancelled.
- An expired unpaid Checkout frees both.

## User Stories

Every story is P1: the feature is not usable without each group, and the five groups are the five tickets.

### Admin: platform voucher management

1. [P1] As an Admin, I want to create a global platform voucher, so that every Buyer can use it.
   - Independent test: `POST /api/v1/admin/platform-vouchers {kind: GLOBAL, code, title, discountType: PERCENTAGE, value: 10, minSpend, maxDiscount, usageLimit, validFrom, validUntil}` → 201 with the voucher, its code stored uppercase, and `usedCount` 0.
2. [P1] As an Admin, I want to create a code-only platform voucher, so that only Buyers who know the code can use it.
   - Independent test: the same `POST` with `kind: CODE_ONLY` → 201. The voucher is absent from `GET /api/v1/vouchers`.
3. [P1] As an Admin, I want invalid voucher terms refused, so that no voucher can discount nonsense.
   - Independent test: percentage 0 or 101, an amount ≤ 0, negative minimum spend, `validUntil` ≤ `validFrom`, a code outside `[A-Z0-9]{4,20}` (after uppercasing) → 400 with `errors[]` naming each field.
4. [P1] As an Admin, I want a platform code to be unique, so that a code always means one voucher.
   - Independent test: a second create with the same code in other letter case → 409 `PROMOTION_CODE_TAKEN`.
5. [P1] As an Admin, I want to list platform vouchers newest first with how many times each was used, so that I can see what is running.
   - Independent test: two vouchers → `GET /api/v1/admin/platform-vouchers?page=0&size=20` lists them newest first with `usedCount`, `kind`, window and status (`UPCOMING`, `ACTIVE`, `EXPIRED`, `DEACTIVATED`).
6. [P1] As an Admin, I want a platform voucher's detail, so that I can check its terms.
   - Independent test: `GET /api/v1/admin/platform-vouchers/{id}` → every term plus `usedCount` and status. An unknown id → 404 `PROMOTION_VOUCHER_NOT_FOUND`.
7. [P1] As an Admin, I want to edit any term of a voucher nobody has used, so that I can fix mistakes.
   - Independent test: `PUT …/{id}` with every editable field, changing value and minimum spend on an unused voucher → 200 with the new terms.
8. [P1] As an Admin, I want a used voucher's money terms locked, so that Buyers who used it and Buyers still using it get the same deal.
   - Independent test: after one Redemption, a `PUT` that changes `discountType`, `value`, `minSpend` or `maxDiscount`, or moves `validUntil` earlier → 409 `PROMOTION_TERMS_LOCKED`. The same values re-sent with a new title, a later `validUntil` or a higher `usageLimit` → 200. A `usageLimit` below `usedCount` → 422 `PROMOTION_USAGE_LIMIT_BELOW_USED`.
9. [P1] As an Admin, I want to deactivate a voucher, so that I can stop a promotion early.
   - Independent test: `POST …/{id}/deactivate` → 204, and a repeat → 204. The voucher's status is `DEACTIVATED`, it leaves the public list and wallets, and any `PUT` → 409 `PROMOTION_VOUCHER_DEACTIVATED`.

### Seller: shop voucher management

10. [P1] As a Seller, I want to create a voucher for my Shop, so that I can attract Buyers.
    - Independent test: `POST /api/v1/seller/vouchers {code, title, discountType: FIXED_AMOUNT, value, minSpend, usageLimit, validFrom, validUntil}` → 201, attached to the caller's Shop. The same code in another Shop also → 201. The same code twice in one Shop → 409 `PROMOTION_CODE_TAKEN`.
11. [P1] As a Seller, I want to list, view, edit and deactivate my Shop's vouchers under the same rules as an Admin, so that I can manage my promotions.
    - Independent test: the stories 5–9 checks against `/api/v1/seller/vouchers`, scoped to the caller's Shop.
12. [P1] As a Seller, I want another Shop's vouchers to be invisible to me, so that Shops can't touch each other's promotions.
    - Independent test: `GET`, `PUT` or deactivate of another Shop's voucher id → the same 404 `PROMOTION_VOUCHER_NOT_FOUND` body as an unknown id.

### Public reads

13. [P1] As anyone, I want to see the active global platform vouchers, so that I know what the platform offers.
    - Independent test: an active global, an upcoming global, a code-only and a deactivated voucher → anonymous `GET /api/v1/vouchers` lists only the active global one, ordered by `validUntil` ascending.
14. [P1] As anyone, I want to see a Shop's active vouchers, so that I know what it offers.
    - Independent test: `GET /api/v1/shops/{slug}/vouchers` lists that Shop's active, non-deactivated vouchers by `validUntil` ascending. An unknown Slug and an inactive Shop's Slug answer the same 404 `SHOP_NOT_FOUND` body.
15. [P1] As anyone, I want to see upcoming vouchers too, so that I can plan a purchase.
    - Independent test: `?availability=upcoming` on either list returns only vouchers whose window hasn't started.

### Buyer: voucher wallet and Claim

16. [P1] As a Buyer, I want to see my voucher wallet, so that I know which platform vouchers I can apply.
    - Independent test: `GET /api/v1/me/voucher-wallet` lists every active or upcoming global voucher plus the code-only ones I claimed. It excludes vouchers I have redeemed and deactivated or expired ones.
17. [P1] As a Buyer, I want to Claim a code-only voucher by entering its code, so that it enters my wallet.
    - Independent test: `POST /api/v1/me/voucher-wallet/claims {code: "summer10"}` → 201 with the voucher. It then appears in my wallet and in no other Buyer's.
18. [P1] As a Buyer, I want a repeated Claim to just succeed, so that a double tap does no harm.
    - Independent test: the same Claim twice → 201, then 200, and one wallet entry.
19. [P1] As a Buyer, I want a wrong code and a code that doesn't exist to look the same, so that nobody can probe for codes.
    - Independent test: an unknown code, a shop voucher's code and a global voucher's code → the same 404 `PROMOTION_VOUCHER_NOT_FOUND` body.
20. [P1] As a Buyer, I want to be told when a code has expired or been deactivated, so that I don't keep trying.
    - Independent test: Claim of an expired or deactivated code-only voucher → 422 `PROMOTION_VOUCHER_NOT_ACTIVE`. An upcoming one → 201.
21. [P1] As the platform, I want Claim attempts rate-limited per User, so that codes can't be guessed by brute force.
    - Independent test: 10 Claims within 15 minutes succeed or fail normally, and the 11th → 429 with `Retry-After`.

### Buyer: vouchers in the Cart

22. [P1] As a Buyer, I want to apply a platform voucher from my wallet to my Cart, so that I see the discount before checkout.
    - Independent test: `PUT /api/v1/me/cart/platform-voucher {voucherId}` → 200 with the Cart showing the applied voucher and its savings. A voucher not in my wallet → 422 `PROMOTION_VOUCHER_NOT_IN_WALLET`.
23. [P1] As a Buyer, I want to apply one of a Shop's vouchers to that Shop's items, so that I get the Shop's discount.
    - Independent test: `PUT /api/v1/me/cart/shops/{shopId}/voucher {voucherId}` → 200 with that Shop's group showing the voucher and its savings. Another Shop's voucher → 404 `PROMOTION_VOUCHER_NOT_FOUND`. A Shop with no item in my Cart → 422 `CART_SHOP_NOT_IN_CART`.
24. [P1] As a Buyer, I want applying a second voucher to replace the first, so that I don't need to remove it first.
    - Independent test: two `PUT`s with different vouchers → the Cart holds only the second. The same `PUT` repeated → the same Cart.
25. [P1] As a Buyer, I want to remove an applied voucher, so that I can change my mind.
    - Independent test: `DELETE /api/v1/me/cart/platform-voucher` and `DELETE /api/v1/me/cart/shops/{shopId}/voucher` → 200 with no voucher applied. Repeating either → 200.
26. [P1] As a Buyer, I want an ineligible voucher refused with the reason, so that I'm never shown a discount I won't get.
    - Independent test: apply when below minimum spend → 422 `PROMOTION_MIN_SPEND_NOT_MET`; upcoming, expired or deactivated → 422 `PROMOTION_VOUCHER_NOT_ACTIVE`; usage limit reached → 422 `PROMOTION_USAGE_EXHAUSTED`; already used by me → 422 `PROMOTION_ALREADY_REDEEMED`. The Cart is unchanged in each case.
27. [P1] As a Buyer, I want my Cart to show every voucher I could use and what each saves, so that I can pick the best one.
    - Independent test: `GET /api/v1/me/cart` lists:
      - each Shop group's active vouchers with `savings` or a `reason`;
      - at top level, my wallet's vouchers with `savings` or a `reason`.
      - All of it is computed on selected items only.
28. [P1] As a Buyer, I want an applied voucher that stopped qualifying to stay, marked with the reason, so that nothing changes behind my back.
    - Independent test: apply a shop voucher (minimum spend 200,000), then lower quantities to 150,000 → `GET` shows it applied with `applicable: false`, `reason: PROMOTION_MIN_SPEND_NOT_MET` and savings 0. Deselect all of that Shop's items → the reason is `NO_SELECTED_ITEMS`.
29. [P1] As a Buyer, I want Cart totals after discounts, so that I know what I'll pay before shipping.
    - Independent test: the Cart shows `merchandiseTotal`, `shopDiscountTotal`, `platformDiscount` and `subtotal` = merchandise − both discounts, for selected items.

### Buyer: checkout with vouchers

30. [P1] As a Buyer, I want checkout to apply my Cart's vouchers to my Orders, so that I pay the discounted price.
    - Independent test: two Shops with a shop voucher on one and a platform voucher → `POST /api/v1/me/checkouts` → 201. Each Order shows `shopDiscount` and `platformDiscount` (its share). The Checkout shows the platform voucher code and its total discount.
31. [P1] As a Buyer, I want each Order's payable to be merchandise minus its discounts plus shipping, with shipping never discounted, so that the amounts add up.
    - Independent test: known prices and vouchers → each Order's `payable` = merchandise − shopDiscount − platformDiscount + shippingFee, the shares sum to the Checkout's platform discount, and the Payment amount is the sum of the payables.
32. [P1] As a Buyer, I want checkout refused while an applied voucher no longer qualifies, so that I'm never charged more than I was shown.
    - Independent test: an applied voucher that turned ineligible → 422 `ORDER_VOUCHER_INELIGIBLE` with the voucher id and reason code. No Checkout, Order, Reservation or Redemption exists afterwards.
33. [P1] As a Buyer, I want a voucher whose last use another Buyer took first refused at checkout, so that the usage limit holds.
    - Independent test: a voucher with usage limit 1 applied in two Carts → the first checkout → 201, the second → 422 `ORDER_VOUCHER_INELIGIBLE` with reason `PROMOTION_USAGE_EXHAUSTED`.
34. [P1] As a Buyer, I want the used vouchers cleared from my Cart after checkout, so that my next purchase starts clean.
    - Independent test: after checkout the Cart has no platform voucher and no shop voucher on the checked-out Shops.
35. [P1] As a Buyer, I want a Shop I didn't check out to keep its voucher, so that my partial checkout leaves the rest alone.
    - Independent test: Shop B's items deselected with its voucher applied → checkout of Shop A → 201. Shop B's voucher is still applied, and nothing was redeemed for it.
36. [P1] As a Buyer or a Seller, I want an Order's detail to show its discounts and the voucher codes, so that the amounts are explained.
    - Independent test: `GET /api/v1/me/orders/{id}` and `GET /api/v1/seller/orders/{id}` show `shopDiscount`, `shopVoucherCode`, `platformDiscount` and the lists' summaries show the payable after discount.

### Releasing usage

37. [P1] As a Buyer, I want a cancelled Order's shop voucher to be usable again, so that I don't lose it for a purchase that didn't happen.
    - Independent test: checkout with a shop voucher, then cancel the Order (as Buyer or as Seller) → the voucher's `usedCount` drops by 1, and the same Buyer can apply and redeem it again.
38. [P1] As a Buyer, I want my platform voucher back when every Order of the Checkout is cancelled, so that I can use it on another purchase.
    - Independent test: a two-Shop checkout with a platform voucher, both Orders cancelled → the voucher is back in my wallet and `usedCount` dropped by 1.
39. [P1] As a Buyer, I want a partly cancelled Checkout to keep the platform voucher used, so that the rule is predictable.
    - Independent test: cancel one of two Orders → the platform voucher stays redeemed, and the cancelled Order's voided or refunded amount is its payable, which is already net of its share.
40. [P1] As a Buyer, I want an expired unpaid Checkout to release every voucher it used, so that a failed payment costs me nothing.
    - Independent test: a MoMo Checkout with both voucher kinds, the expiry job run past the timeout with `TestClock` → both vouchers' `usedCount` drop by 1 and both are usable again.

## Non-Functional Requirements

| # | Area | Requirement | How it is checked |
|---|---|---|---|
| 1 | Security | `/api/v1/admin/platform-vouchers/**` needs `ADMIN`, `/api/v1/seller/vouchers/**` needs `SELLER` (403 otherwise). A Seller with no Shop gets 404 `SHOP_NOT_FOUND`. `/api/v1/me/**` needs a signed-in User (401). `GET /api/v1/vouchers` and `GET /api/v1/shops/{slug}/vouchers` are public. | `SecuredEndpointsIT` (automatic); `SellerVoucherIT`, `AdminVoucherIT`. |
| 2 | Security | The Seller's Shop is resolved from the principal, never from the request. Another Shop's voucher answers the same 404 body as an unknown one (required test: ownership rule). | `SellerVoucherIT`. |
| 3 | Security | A Claim with a wrong code, a shop code or a global code answers the same 404 body. Public and wallet responses never carry `usedCount`, `usageLimit` or a code-only voucher another Buyer claimed. | `VoucherClaimIT`; the list ITs assert the field set. |
| 4 | Limits | Claim: 10 attempts per User per 15 minutes through Bucket4j (`RateLimitApi`), success and failure alike, then 429 with `Retry-After`. The value is written into security.md's abuse-protection table, adding Claim to OD-05's resolved items. | `VoucherClaimRateLimitIT`. |
| 5 | Limits | Codes: `[A-Z0-9]{4,20}` after uppercasing. Title 1–100 characters. Percentage 1–100, fixed amount > 0. Minimum spend ≥ 0, maximum discount > 0 if set, usage limit ≥ 1 if set. `validUntil` > `validFrom`. The Admin and Seller lists are offset pages (`page`, `size`). The public lists are keyset feeds (`cursor`, `size`) on `(validUntil, id)`, per api.md § Pagination (ticket-review F-05). An undecodable cursor gets 400 `VALIDATION_FAILED`. `size` defaults to 20, at most 100. | `AdminVoucherIT`, `SellerVoucherIT` (validation); the list ITs (required test: paginated endpoint). |
| 6 | Money | Amounts are `numeric(19,2)` plus `currency`, in whole đồng. A percentage discount is rounded down to a whole đồng, then capped by the maximum discount and by its base. It is 0 when the base is below minimum spend or ≤ 0. The platform discount's base is Σ(merchandise − shop discount). Its split is proportional and rounded down, with the remainder given one đồng at a time in Order-id order, never above an Order's merchandise − shop discount. The database checks `payable = merchandise − shop_discount − platform_discount + shipping` and `shop_discount + platform_discount ≤ merchandise`. | `VoucherDiscountTest`, `PlatformDiscountSplitTest` (unit); `CheckoutVoucherIT`; migration constraints (review). |
| 7 | Concurrency | `used_count` never exceeds `usage_limit`: N Buyers racing for the last M uses give M Redemptions. One Buyer never holds two Redemptions of one voucher (unique `(voucher_id, user_id)`). Two concurrent Claims of one voucher by one Buyer leave one Claim. Editing locked terms racing the first Redemption ends with either the edit refused or the Redemption on the new terms, never a Redemption on terms that changed after it. Two cancels of one Checkout's Orders release the platform voucher once. A release racing a Redemption of the last use never takes `used_count` below 0 or above the limit. A cancel racing another Buyer's checkout of the same vouchers and Variant both finish, with no deadlock. | `RedemptionRaceIT`, `VoucherClaimRaceIT`, `VoucherEditRaceIT`, `VoucherReleaseRaceIT` (required test: contended write path). |
| 8 | Consistency | Redemption runs inside checkout's single local transaction (ADR-0007): an ineligible or exhausted voucher rolls back the whole checkout. Release runs in the same transaction as the Cancellation or the Checkout expiry that causes it. | `CheckoutVoucherIT` (refusal leaves nothing); `VoucherReleaseIT`. |
| 9 | Idempotency | Voucher create (Admin and Seller) accepts an optional `Idempotency-Key`, because a duplicate create makes a second voucher. Edit (`PUT`), deactivate, Cart apply and remove, and Claim take no key. Each is naturally idempotent: a `PUT` stores the same state, deactivate is guarded, and a Claim is `ON CONFLICT DO NOTHING` on `(voucher_id, user_id)`. Their repeats are tested as plain repeats, not replays. This narrows concurrency.md § Duplicate delivery for new endpoints (F-02, user decision 2026-12-24). | `VoucherIdempotencyIT` (create replay); the repeat tests `AdminVoucherIT.repeatedEditIsSame` and those of stories 9, 18, 24, 25. |
| 10 | Performance | `GET /me/cart` with vouchers, the wallet and every list are built in a fixed number of queries, whatever the number of Shops, items or vouchers. Checkout adds a fixed number of statements per voucher applied. | `QueryCounter` guards in `CartVoucherIT`, `VoucherWalletIT` and the list ITs (required test: heavy read endpoint). |
| 11 | Retention | Vouchers and Claims are never deleted (deactivation only). A Redemption row is deleted only when its usage is released, a deliberate hard delete (F-10). The Order keeps its discount amounts and voucher codes regardless. | Review. |
| 12 | Observability | One INFO line per voucher create, edit and deactivate (voucher ID, actor role), per Redemption (voucher ID, User ID, Checkout ID) and per release (voucher ID, Checkout or Order ID, cause). The codes Buyers enter at Claim are never logged. | Review. |

## Implementation Decisions

### Modules and edges

- **`promotion` is born.** It owns vouchers, Claims, Redemptions, the discount calculation and the split, and serves the voucher endpoints.
  - Edges, declared in its `package-info` (ADR-0037):
    - `shared`;
    - `platform` (`RateLimitApi` for Claim, `IdempotencyApi` for the optional create key);
    - `shop::api` and `shop::id` (the Seller's Shop; `publicShop(slug)` for the public shop voucher list);
    - `identity::api` and `identity::id` (the caller).
  - It depends on neither `cart` nor `order`.
- **`cart` gains `promotion::api`.** It stores which vouchers are applied, and asks `promotion` to quote them.
- **`order` gains `promotion::api`.** This edge is already planned in architecture.md. Checkout redeems, and Cancellation and Checkout expiry release.

### `PromotionApi`

- **`quote(buyer, basket)`**:
  - Input: the basket is, per Shop, the selected merchandise total and the applied shop voucher id, plus the applied platform voucher id.
  - Per Shop: its active vouchers with savings or reason, and the applied one with `applicable`, reason and savings.
  - Top level: the wallet's vouchers with savings or reason, the applied platform voucher with `applicable`, reason and savings, and the Platform discount share per Shop.
  - A pure read with no locks.
- **`checkApplicable(buyer, voucherId, target)`**: the eligibility check the apply endpoints run, with `target` being the platform or one Shop with its selected merchandise. It throws the `PROMOTION_*` code.
- **`redeem(buyer, checkoutId, redemptions)`**: one entry per voucher, with the Order ID for shop vouchers. For each voucher in id order:
  - the guarded `UPDATE vouchers SET used_count = used_count + 1 WHERE id = ? AND deactivated_at IS NULL AND now within window AND (usage_limit IS NULL OR used_count < usage_limit)` (ADR-0029);
  - then the `voucher_redemptions` insert. Its unique-constraint violation maps to `PROMOTION_ALREADY_REDEEMED`.
  - Zero rows updated throws `PROMOTION_USAGE_EXHAUSTED` or `PROMOTION_VOUCHER_NOT_ACTIVE`.
- **`releaseShop(orderId)` and `releasePlatform(checkoutId)`**: delete the Redemption row, then the guarded `UPDATE … SET used_count = used_count - 1 WHERE id = ? AND used_count > 0`. A missing row is a no-op, so a repeated release is harmless.
- **Reason values** (`reason` in the Cart response and in `ORDER_VOUCHER_INELIGIBLE`): `PROMOTION_VOUCHER_NOT_IN_WALLET`, `PROMOTION_VOUCHER_NOT_ACTIVE`, `PROMOTION_MIN_SPEND_NOT_MET`, `PROMOTION_USAGE_EXHAUSTED`, `PROMOTION_ALREADY_REDEEMED`, and `NO_SELECTED_ITEMS` (a Shop with an applied voucher but no selected item). The first five are the error codes of the same names. `NO_SELECTED_ITEMS` is only a reason, never an error code.
- **Discount rules:** the pure function behind every number is a voucher's terms applied to a base amount, plus the Platform discount share split over a list of (Order key, cap). Both live in `promotion` and are unit-tested.

### Checkout and release flow

Everything below runs in the existing checkout transaction (order-lifecycle).

- **What `CartApi` adds:** its checkout read also returns the applied vouchers and the quote, from the same code as `GET /me/cart`.
- **Refusal:** if an applied voucher on a checked-out Shop, or the platform voucher, is not applicable, `order` throws `ORDER_VOUCHER_INELIGIBLE` with the voucher id and the `PROMOTION_*` reason. A Shop with no selected items is not checked out, so its voucher is ignored.
- **Redeem:** after the Orders are created, `order` calls `redeem`. A refusal from the guarded UPDATE (another Buyer took the last use) is mapped to `ORDER_VOUCHER_INELIGIBLE` and rolls back everything.
- **Lock order:** the User row (`CartApi`), the platform voucher row, the shop voucher rows by id, then Stock by Variant id. It matches legacy and transactions.md's checkout section.
- **Cart clearing:** the removal of checked-out items also clears the platform voucher and the checked-out Shops' vouchers.
- **One lock order for every writer of voucher rows** (ticket-review F-04, 2026-12-24): platform vouchers, then shop vouchers by id, then Stock. Checkout, Cancellation and Checkout expiry all follow it, so none can hold a Stock row while waiting for a voucher row that another holds.
- **Cancellation:** in its transaction, after the guarded status change and **before** `InventoryApi.release`:
  - If the Checkout has a platform voucher, `order` locks the Checkout row (`SELECT … FOR UPDATE`, a row checkout never locks). If every Order of the Checkout is now cancelled, it calls `releasePlatform(checkoutId)`.
  - It then calls `releaseShop(orderId)` if the Order used a shop voucher.
  - Only then does it call `InventoryApi.release` and `PaymentApi.voidLine`.
- **Checkout expiry** (the job `momo-payment` builds): in its transaction, before releasing Reservations, it releases every expired Checkout's platform vouchers, ordered by voucher id. It then releases their shop vouchers, ordered by voucher id.

### Endpoints

| Endpoint | Caller | Answer |
|---|---|---|
| `POST /api/v1/admin/platform-vouchers` | Admin | 201, voucher (optional `Idempotency-Key`) |
| `GET /api/v1/admin/platform-vouchers?page=&size=` | Admin | offset page, newest first, with `usedCount` and status |
| `GET /api/v1/admin/platform-vouchers/{id}` | Admin | detail |
| `PUT /api/v1/admin/platform-vouchers/{id}` | Admin | 200, voucher |
| `POST /api/v1/admin/platform-vouchers/{id}/deactivate` | Admin | 204 |
| `POST`, `GET`, `GET {id}`, `PUT {id}`, `POST {id}/deactivate` under `/api/v1/seller/vouchers` | Seller | as above, scoped to the caller's Shop |
| `GET /api/v1/vouchers?availability=&cursor=&size=` | public | keyset feed of global platform vouchers, `validUntil` ascending, then id |
| `GET /api/v1/shops/{slug}/vouchers?availability=&cursor=&size=` | public | keyset feed of the Shop's vouchers, `validUntil` ascending, then id |
| `GET /api/v1/me/voucher-wallet` | Buyer | wallet, `validUntil` ascending, unpaged (bounded by what an Admin issues) |
| `POST /api/v1/me/voucher-wallet/claims` `{code}` | Buyer | 201 for a new Claim, 200 for a repeat, voucher |
| `PUT` / `DELETE /api/v1/me/cart/platform-voucher` `{voucherId}` | Buyer | 200, Cart |
| `PUT` / `DELETE /api/v1/me/cart/shops/{shopId}/voucher` `{voucherId}` | Buyer | 200, Cart |

- The Cart writes take the caller's User row lock first, like every Cart write.
- The voucher `DELETE`s answer 200 with the Cart, a deviation from api.md recorded above (F-06).
- `availability` is `active` (default) or `upcoming`.
- The Cart, Checkout and Order responses gain the fields in stories 27–29, 30 and 36.

### Schema

All new tables come in new Flyway migrations, one per owning module. No existing migration is edited.

- **`promotion`:**
  - `vouchers(id, kind PLATFORM|SHOP, shop_id, platform_kind GLOBAL|CODE_ONLY, code, title, discount_type FIXED_AMOUNT|PERCENTAGE, discount_value, min_spend, max_discount, usage_limit, used_count, currency, valid_from, valid_until, deactivated_at, created_at, updated_at, created_by, updated_by, version)`, an aggregate root (persistence.md).
  - Its checks:
    - `shop_id` is set exactly when `kind = SHOP`, and `platform_kind` exactly when `kind = PLATFORM`;
    - the percentage is ≤ 100 and every value > 0;
    - `used_count` ≥ 0, and `used_count ≤ usage_limit` when the limit is set;
    - `valid_until > valid_from`.
  - Its unique indexes:
    - `(code) WHERE kind = 'PLATFORM'`;
    - `(shop_id, code) WHERE kind = 'SHOP'`.
  - Indexes for each list: `(kind, platform_kind, valid_until)` and `(shop_id, valid_until)`.
  - `voucher_claims(id, voucher_id, user_id, created_at, updated_at)`, unique `(voucher_id, user_id)`, index `(user_id)` for the wallet. `created_at` is the Claim time. A Claim inserts with `ON CONFLICT DO NOTHING` on the unique constraint.
  - `voucher_redemptions(id, voucher_id, user_id, checkout_id, order_id, discount, currency, created_at, updated_at)`, unique `(voucher_id, user_id)`, indexes on `user_id`, `checkout_id` and `order_id`. `created_at` is the Redemption time. `order_id` is set for shop vouchers and null for platform vouchers.
- **`cart`:**
  - `carts(id, user_id, platform_voucher_id, created_at, updated_at, created_by, updated_by, version)`, unique `(user_id)`, index `(platform_voucher_id)`, created on first use.
  - `cart_shop_vouchers(id, cart_id, shop_id, voucher_id, created_at, updated_at)`, unique `(cart_id, shop_id)`, indexes on `shop_id` and `voucher_id`.
  - Every table above has `id` as a UUIDv7 primary key, and an index on each foreign-key column a key doesn't cover (persistence.md, ticket-review F-08).
- **`order`:**
  - `orders` gains `shop_discount` (default 0), `platform_discount` (default 0) and `shop_voucher_code`, and its `payable` check is replaced as in NFR 6.
  - `checkouts` gains `platform_voucher_code` and `platform_discount_total` (default 0).

### Error codes

| Code | Status | When |
|---|---|---|
| `PROMOTION_VOUCHER_NOT_FOUND` | 404 | unknown id, another Shop's voucher, a wrong or non-code-only Claim code |
| `PROMOTION_VOUCHER_NOT_IN_WALLET` | 422 | applying a platform voucher the Buyer doesn't hold |
| `PROMOTION_VOUCHER_NOT_ACTIVE` | 422 | upcoming, expired or deactivated at apply; expired or deactivated at Claim |
| `PROMOTION_MIN_SPEND_NOT_MET` | 422 | the selected merchandise is below the minimum spend |
| `PROMOTION_USAGE_EXHAUSTED` | 422 | the usage limit is reached |
| `PROMOTION_ALREADY_REDEEMED` | 422 | the Buyer has already used this voucher |
| `PROMOTION_CODE_TAKEN` | 409 | the code exists in that scope |
| `PROMOTION_TERMS_LOCKED` | 409 | a `PUT` that changes a locked term after the first Redemption |
| `PROMOTION_VOUCHER_DEACTIVATED` | 409 | editing a deactivated voucher |
| `PROMOTION_USAGE_LIMIT_BELOW_USED` | 422 | a usage limit below `usedCount` |
| `SHOP_NOT_FOUND` (owned by `shop`) | 404 | the shop voucher list's Slug is unknown or its Shop isn't `ACTIVE` |
| `CART_SHOP_NOT_IN_CART` | 422 | applying a shop voucher for a Shop with no item in the Cart |
| `ORDER_VOUCHER_INELIGIBLE` | 422 | checkout with an applied voucher that no longer qualifies, with `voucherId` and `reason` in the problem details |

The Cart apply endpoints answer `promotion`'s codes unchanged.

### Documents to update

| With | Document | Change |
|---|---|---|
| Ticket 01 | architecture.md | the `promotion` row becomes `built`, with its edges |
| Ticket 01 | concurrency.md § Duplicate delivery, § Idempotent requests | new naturally idempotent endpoints take no key; voucher create joins the optional-key list (F-02) |
| Tickets 01, 04, 06 | persistence.md | the ownership map gains `promotion`'s tables as each is created |
| Ticket 04 | security.md, open-decisions.md | the Claim limit, and OD-05 notes Claim as resolved |
| Ticket 05 | architecture.md | the `cart` row gains `promotion::api` and its two tables |
| Ticket 06 | concurrency.md § Vouchers | the guarded increment, the edit guard and the lock order |
| Ticket 06 | transactions.md § Checkout | the voucher steps |
| Tickets 07, 08 | concurrency.md, transactions.md | the release rules, the Checkout-row lock, the release in the expiry job |

## Testing Decisions

A good test drives the public HTTP API and asserts responses and later reads. It never asserts which repository or class ran, and never sets up state through SQL. Setup goes through public APIs:
- Admins, Sellers and Buyers with `AuthSupport` and `SellerSupport`.
- Products and Stock with `CatalogSupport`.
- Carts with `CartSupport`.
- Checkouts and transitions with `OrderSupport`.
- A new `VoucherSupport` creates vouchers over the Admin and Seller endpoints.

`OrderFixtures` remains the one way to reach an `AWAITING_PAYMENT` Checkout until `momo-payment` exists. `TestClock` moves voucher windows forward.

### Seams (confirmed by the user, 2026-12-24)

1. **The HTTP API in `*IT` classes.** This is the main seam: management, public lists, wallet and Claim, Cart apply and remove, checkout and cancel. `PromotionApi` gets no tests of its own: every flow runs through it. Races use `RaceSupport.raceAll`.
2. **`VoucherDiscountTest` and `PlatformDiscountSplitTest`,** unit tests of the pure discount and split functions. They cover rounding, caps, minimum spend at the boundary, zero and negative bases, and a remainder bigger than one Order's cap.
3. **The Checkout expiry job, called directly in an `*IT`.** The test moves `TestClock` past the timeout and asserts through `GET`, as order-lifecycle does.

`ModularityTest` checks the new module and edges, and `ArchitectureRulesTest` checks its layers.

### Test classes

| Class | Covers |
|---|---|
| `AdminVoucherIT` | stories 1–9 (story 8 with ticket 06); validation; 403 without `ADMIN` |
| `SellerVoucherIT` | stories 10–12; 403 without `SELLER`; no Shop |
| `VoucherCodeRaceIT` | two creates of one code: one 201, one 409 |
| `VoucherIdempotencyIT` | NFR 9: create replay, payload mismatch |
| `PublicVoucherListIT` | stories 13–15; paging; field set; `QueryCounter` |
| `VoucherWalletIT` | story 16; `QueryCounter` |
| `VoucherClaimIT` | stories 17–20 |
| `VoucherClaimRateLimitIT` | story 21, NFR 4 |
| `VoucherClaimRaceIT` | NFR 7: parallel Claims of one voucher by one Buyer |
| `CartVoucherIT` | stories 22–29 (the exhausted and already-redeemed cases of story 26 with ticket 06); `QueryCounter` across several Shops |
| `CheckoutVoucherIT` | stories 30–36; refusal leaves nothing |
| `RedemptionRaceIT` | story 33, NFR 7: the last M uses among N Buyers |
| `VoucherEditRaceIT` | NFR 7: locked edit against the first Redemption |
| `VoucherReleaseIT` | stories 37–40 |
| `VoucherReleaseRaceIT` | NFR 7: two cancels of one Checkout; release against a Redemption of the last use; cancel against a checkout of the same vouchers and Variant (lock order) |
| `VoucherDiscountTest`, `PlatformDiscountSplitTest` | NFR 6 |

### Prior art

- `CheckoutStockRaceIT`, `CartAddRaceIT`, `StockSetRaceIT`: `RaceSupport.raceAll` on a guarded counter.
- `CheckoutIT`: a refusal that leaves nothing behind.
- `OrderTransitionIdempotencyIT`, `AddressIdempotencyIT`: optional-key replay.
- `CheckoutRateLimitIT` and the auth rate-limit ITs: Bucket4j 429 with `Retry-After`.
- `SellerOrderDetailIT`: another Shop's resource answers the same 404 body.
- `CartViewIT`, `AdminUserListIT`: `QueryCounter` and paging guards.
- `AutoCompletionIT`: a job called directly with `TestClock`.
- `ProductTest`, `OrderTest`: pure rules as unit tests.

## Out of Scope

- **Product, category or new-buyer targeting:** rejected (Q1). Scope is the whole amount.
- **Free-shipping vouchers, or discounting shipping:** rejected (Q2).
- **Recomputing the platform discount when one Order is cancelled:** rejected (Q3). The share is lost and the voucher is released only when every Order is cancelled.
- **More than one platform voucher per Cart, or more than one voucher per Shop:** rejected (backend-rebuild ticket 09).
- **Allocating a platform voucher to specific Users:** rejected (ticket 09). A global voucher, or a code-only one to Claim, covers it.
- **Deleting a voucher, or reactivating a deactivated one:** rejected (Q5, Q17). Create a new one.
- **Hidden shop vouchers entered by code:** rejected (Q7). Every shop voucher is public.
- **Savings sort and the `applicableToCart` filter on the lists:** rejected. They moved into the Cart response (ticket 09). The `discountType` filter is also rejected (Q16).
- **Removing an ineligible voucher automatically:** rejected (Q4).
- **Claim caps:** rejected (Q6).
- **Vouchers with buy now:** `buy-now` (step 19) adds voucher ids to its own request.
- **Admin moderation of shop vouchers:** not planned.
- **Voucher emails or notifications:** not planned.
- **A Seller using their own Shop's voucher:** can't happen. `CART_OWN_PRODUCT` keeps their items out of their Cart.

## Issues

Tickets are in `issues/`, one file each, carrying their Requirements → tests table and their Contended writes line (specs.md#tickets). Every story is P1. The grilling planned five tickets (Q21). to-tickets split them into eight so that each fits one session (user decision, 2026-12-24):
- The first ticket was split into platform vouchers, shop vouchers and public lists.
- Release was split into Cancellation and Checkout expiry, so the expiry part alone waits for `momo-payment`.
- Story 8 (locked terms) moved to the checkout ticket, the first point where a Redemption exists.

| # | Ticket | Blocked by | Stories | Contended writes |
|---|---|---|---|---|
| [01](issues/01-platform-vouchers.md) | Platform vouchers (`promotion` is born) | none | 1–7, 9 | one code created twice (`VoucherCodeRaceIT`) |
| [02](issues/02-shop-vouchers.md) | Shop vouchers | 01 | 10–12 | one shop code created twice (`VoucherCodeRaceIT`) |
| [03](issues/03-public-voucher-lists.md) | Public voucher lists (`ShopApi.publicShop`) | 02 | 13–15 | none |
| [04](issues/04-voucher-wallet-and-claim.md) | Voucher wallet and Claim | 01 | 16–21 | parallel Claims (`VoucherClaimRaceIT`) |
| [05](issues/05-vouchers-in-the-cart.md) | Vouchers in the Cart (`quote`, `checkApplicable`, `carts` tables) | 02, 04 | 22–29 | none new: the User row lock (`CartAddRaceIT`) |
| [06](issues/06-checkout-redeems.md) | Checkout redeems (discount columns, split, `redeem`, locked terms) | 05 | 8, 30–36 | the last uses (`RedemptionRaceIT`); locked edit against the first Redemption (`VoucherEditRaceIT`) |
| [07](issues/07-release-on-cancellation.md) | Release on Cancellation | 06 | 37–39 | two cancels of one Checkout; release against Redemption; cancel against checkout of the same vouchers and Variant (`VoucherReleaseRaceIT`) |
| [08](issues/08-release-on-checkout-expiry.md) | Release on Checkout expiry | 07, `momo-payment`'s expiry job | 40 | none new |

04 can run in parallel with 02 and 03 once 01 is done: it touches the wallet and Claim classes only. Everything from 05 onwards runs one after the other.

## Further Notes

- **Roadmap position:** step 15, after `momo-payment` (Q9). Tickets 01–07 need only order-lifecycle, which is merged. Ticket 08 waits for `momo-payment`.
- **Branch:** the integration branch `feat/vouchers`, cut from `feat/marketplace-foundation` (git.md).
- **`CONTEXT.md`** gained **Platform discount share** in the same commit as this spec.
- **ADR candidate:** "a cancelled Order's Platform discount share is not handed back" is surprising and a real trade-off (Q3). It is cheap to reverse before Buyers rely on it, so no ADR is written now. Revisit if the rule ever has to survive a change of payment provider.
