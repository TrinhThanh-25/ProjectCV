# 01: Buy-now checkout

**What to build:** `POST /api/v1/me/checkouts` accepts an optional `buyNow` object: one Variant, a quantity, and optionally a Shop voucher and a Platform voucher. It places one Checkout with one Order, cash on delivery, through the cart path's code, and never touches the Cart. The Variant's unavailable reasons, the own-shop refusal, the voucher refusals and the shared gates all apply.

Covers stories 1–6 (P1) and 7–11 (P2).

**Blocked by:** none.

**Status:** ready-for-agent

Spec: [Buy now](../spec.md) (Request, `CartApi.buyNow`, `PromotionApi.requireOfScope`, Checkout flow, Error codes)

- [ ] **Request:** `CheckoutRequest` gains `@Nullable @Valid BuyNow buyNow` with `@NotNull UUID variantId`, `@NotNull @Min(1) Integer quantity`, and the optional `shopVoucherId` and `platformVoucherId`.
- [ ] **`PromotionApi.requireOfScope(voucherId, shopId)`:** the scope half of `checkApplicable`, which now calls it. 404 `PROMOTION_VOUCHER_NOT_FOUND` for an unknown or wrong-scope voucher.
- [ ] **`CartApi.buyNow`:** returns `BuyNowBasket` as the spec describes.
  - `Propagation.MANDATORY`. No lock and no write.
  - The unavailable reason comes from `CartQueryService`'s `reasonOf`, shared rather than copied. An unknown Variant is `PRODUCT_UNAVAILABLE`.
  - It stops before any voucher work when the Buyer owns the Shop or the Variant isn't visible (unknown, `PRODUCT_UNAVAILABLE`, `SHOP_UNAVAILABLE`).
  - Otherwise `requireOfScope` runs for each voucher ID given, then `quote` runs on a one-Shop `Basket`.
- [ ] **`CheckoutItem.cartItemId`** becomes nullable. **`UnavailableItem`** gains `variantId` on both paths.
- [ ] **`CheckoutService`:** the read splits (`selectedForCheckout` or `buyNow`). The refusals follow the spec's one order: email, own Shop (422 `ORDER_OWN_PRODUCT`), visibility, voucher scope, Stock, voucher eligibility. Buy now then shares every later step, and skips `CartApi.remove`. The rate limit and the idempotency scope are unchanged.
- [ ] **Error code:** `ORDER_OWN_PRODUCT` (422).
- [ ] **Controller:** the `@ApiResponse` list gains 404 `PROMOTION_VOUCHER_NOT_FOUND` and `ORDER_OWN_PRODUCT`.
- [ ] **`OrderSupport`:** a buy-now helper.
- [ ] **Documents:**
  - architecture.md: the `order`, `cart` and `promotion` rows.
  - transactions.md § Checkout: the buy-now path.
  - concurrency.md § Vouchers: the lock order without the User row.
  - security.md § Abuse protection: the checkout limit covers both paths.
  - concurrency.md § Idempotent requests: `BuyNowIdempotencyIT` joins the auto list.
- [ ] **OpenAPI:** the committed spec is regenerated.

**Contended writes:**
- More buy-now Buyers than units of one Variant (`BuyNowRaceIT.lastUnitsNeverOversell`).
- One Buyer's buy-now and cart checkout with the same Platform voucher, which the User row lock no longer serialises (`BuyNowRaceIT.buyNowAgainstCartCheckoutOnOnePlatformVoucher`).

| Requirement | Test |
|---|---|
| Story 1 | `BuyNowIT.placesOneOrderOfTheVariant` |
| Story 2 | `BuyNowIT.cartIsUntouched` (same Variant selected, a Shop voucher applied) |
| Story 3 | `BuyNowIT.unknownVariantIsRefused`, `BuyNowIT.hiddenProductIsRefused`, `BuyNowIT.deactivatedShopIsRefused`, `BuyNowIT.outOfStockIsRefused`, `BuyNowIT.quantityAboveStockIsRefused` |
| Story 4 | `BuyNowIT.ownShopIs422` |
| Spec refusal order | `BuyNowIT.refusalOrder` (an unverified Seller's own Variant: 403; a verified one: 422 `ORDER_OWN_PRODUCT`; an unknown Variant with a `shopVoucherId`: 422 `ORDER_ITEMS_UNAVAILABLE`, not 404) |
| Story 5 | `BuyNowIdempotencyIT.replayAnswersTheFirstCheckout` |
| Story 6 | `BuyNowIT.unverifiedEmailIs403`, `BuyNowIT.otherUsersAddressIs422`, `CheckoutRateLimitIT.buyNowCountsTowardTheSameLimit` |
| Story 7 | `BuyNowVoucherIT.shopVoucherDiscountsTheOrder` |
| Story 8 | `BuyNowVoucherIT.platformVoucherDiscountsTheOrder` (leaves the wallet) |
| Story 9 | `BuyNowVoucherIT.ineligibleVoucherIs422` (minimum spend, expired, used up, already used, not in wallet) |
| Story 10, NFR 2 | `BuyNowVoucherIT.wrongScopeVoucherIs404` (unknown, Platform as Shop, another Shop's, Shop as Platform) |
| Story 11 | `BuyNowVoucherIT.cartKeepsTheRedeemedPlatformVoucher` (reason `PROMOTION_ALREADY_REDEEMED`) |
| NFR 1 | `SecuredEndpointsIT` (automatic); `BuyNowIT.unverifiedEmailIs403` |
| NFR 3 | `BuyNowIT.quantityBelowOneIs400`, `BuyNowIdempotencyIT.keyReusedWithCartBodyIs422` |
| NFR 4 | `BuyNowVoucherIT.payableIsNetOfDiscountsPlusShipping` |
| NFR 5 / Required test: contended write | `BuyNowRaceIT.lastUnitsNeverOversell`, `BuyNowRaceIT.buyNowAgainstCartCheckoutOnOnePlatformVoucher` |
| NFR 6 | `BuyNowIT.refusalLeavesNothing`, `BuyNowVoucherIT.ineligibleVoucherLeavesNothing` |
| NFR 7 (checkout part) | Review: the cart path's statements, unchanged |
| Required test: secured endpoint | `SecuredEndpointsIT` (automatic) |
