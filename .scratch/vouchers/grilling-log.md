# Vouchers grilling log

Date: 2026-12-24. Feature step 15 (`vouchers`), owning OD-12's voucher scopes and the platform voucher's share on cancel (backend-rebuild ticket 18).

Inputs: [backend-rebuild ticket 09](../backend-rebuild/issues/09-dispose-cart-and-vouchers.md), tickets 17 and 18, [legacy inventory §8–9](../backend-rebuild/assets/legacy-inventory.md), [cart spec](../cart/spec.md), the order-lifecycle spec (branch `docs/order-lifecycle`). The legacy source is in the private repository (ADR-0021), so legacy rules come from the inventory.

Every answer below followed the recommendation (user, three rounds).

## Round 1: business rules

1. **Scope:** whole amount only. A shop voucher covers its Order's merchandise, and a platform voucher covers the whole Checkout. No product, category or new-buyer targeting.
2. **Stacking:** the shop discount comes first. The platform discount is computed on the sum of (merchandise − shop discount). Shipping is never discounted, and there is no free-shipping type.
3. **Share on cancel:** each Order stores its Platform discount share. A cancelled Order's share is lost, and its refund is its payable. The platform Redemption and its usage are released only when every Order of the Checkout is cancelled.
4. **Applied voucher turns ineligible:** it stays applied, flagged not applicable with a reason and 0 savings. Checkout refuses with 422 while one is applied.
5. **Editing after use:** after the first Redemption, the type, value, minimum spend and maximum discount are locked. The title, a later end date, a higher usage limit (never below the count used) and deactivation stay allowed. There is no delete. Orders keep the amounts they stored.
6. **Claim:** a Buyer can Claim while the voucher is active or upcoming. A Claim consumes no usage and has no cap. Repeating a Claim is a no-op success. Wrong codes return 404. Claims are rate-limited per User.
7. **Codes:** every voucher has one, uppercase `[A-Z0-9]{4,20}`. Platform codes are unique among platform vouchers, and shop codes are unique per Shop. Shop vouchers are all public.
8. **Rounding:** the percentage discount is rounded down to a whole đồng. The platform split is proportional and rounded down. The remainder goes one đồng at a time in Order-id order, within each Order's cap. It is a pure, unit-tested function.
9. **Roadmap:** stays step 15, after MoMo.

## Round 2: API, storage, tickets

10. **Cart writes:**
    - `PUT`/`DELETE /api/v1/me/cart/platform-voucher {voucherId}`
    - `PUT`/`DELETE /api/v1/me/cart/shops/{shopId}/voucher {voucherId}`
    - Each answers the cart and takes the User-row lock.
11. **Cart response:**
    - Per Shop: the applied voucher and the Shop's active vouchers with their savings or reasons.
    - Top level: the applied platform voucher and the wallet with savings.
    - Totals: merchandise, shop discounts, platform discount, subtotal. No shipping.
    - Everything is computed on selected items only.
12. **Selection:** a Shop with no selected items keeps its voucher, flagged not applicable, and checkout ignores it. Checkout clears the vouchers of the checked-out Shops and the platform voucher, inside its transaction.
13. **Storage and edges:**
    - `cart` owns `carts(user_id PK, platform_voucher_id)`, created lazily, and `cart_shop_vouchers(user_id, shop_id, voucher_id)`, unique `(user_id, shop_id)`.
    - `promotion` owns vouchers, claims, redemptions and the calculation behind `PromotionApi`. Its edges are `shared`, `shop::api` and `identity::api`.
    - New edges: `cart → promotion::api` and `order → promotion::api`. `promotion` depends on neither.
14. **Checkout request:** unchanged. The vouchers are read from the cart. Buy-now adds its own voucher fields later.
15. **Error codes:** superseded by Q19.
16. **Reads:**
    - `GET /api/v1/vouchers`: global platform vouchers.
    - `GET /api/v1/shops/{slug}/vouchers`
    - `GET /api/v1/me/voucher-wallet`: global plus claimed, minus redeemed or expired.
    - `POST /api/v1/me/voucher-wallet/claims {code}`
    - The lists take `availability=active|upcoming` (default active), are ordered by end date ascending and use offset pages. No `discountType` filter.
17. **Management:**
    - `/api/v1/admin/platform-vouchers` and `/api/v1/seller/vouchers` (the caller's Shop).
    - Create, list with the used count, detail, edit and `POST …/{id}/deactivate`.
    - Deactivation is one-way. Create takes an optional `Idempotency-Key`.
18. **Tickets:** superseded by Q21.

## Round 3: conformance

19. **Error codes** follow `<MODULE>_<REASON>` (api.md):
    - `PROMOTION_VOUCHER_NOT_FOUND` (404)
    - `PROMOTION_VOUCHER_NOT_IN_WALLET`, `PROMOTION_VOUCHER_NOT_ACTIVE`, `PROMOTION_MIN_SPEND_NOT_MET`, `PROMOTION_USAGE_EXHAUSTED`, `PROMOTION_ALREADY_REDEEMED` (422)
    - `PROMOTION_CODE_TAKEN` (409)
    - `ORDER_VOUCHER_INELIGIBLE` (422)
    - The cart passes `promotion`'s codes through.
20. **Claim rate limit:** 10 attempts per User per 15 minutes, failed and successful alike, with 429 and `Retry-After`. It goes into security.md, and OD-05 is narrowed.
21. **Tickets (5, all P1):**
    1. `promotion` with management and public lists
    2. Wallet and Claim
    3. Vouchers in the cart
    4. Checkout redeems: discount columns, split, usage, Redemption, clearing, the last-usage race
    5. Release on Cancellation and Checkout expiry, the release-versus-redeem race

## Glossary

- `CONTEXT.md`: added **Platform discount share**.
