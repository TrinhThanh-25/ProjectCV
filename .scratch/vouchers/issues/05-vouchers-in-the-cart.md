# 05: Vouchers in the Cart

**What to build:** a Buyer applies one platform voucher from their wallet and one shop voucher per Shop to their Cart, replaces or removes them, and sees, for the selected items:
- every voucher they could use and what each would save;
- the applied ones, flagged with a reason when they stop qualifying;
- the totals after discount.

An ineligible voucher is refused with its reason.

Covers stories 22–29 (P1).

**Blocked by:** 02 (Shop vouchers), 04 (Voucher wallet and Claim).

**Status:** ready-for-agent

Spec: [Vouchers](../spec.md) (`PromotionApi`: `quote`, `checkApplicable`; Schema: `cart`; Endpoints; Error codes)

- [ ] **Discount rules:** the pure discount function and the Platform discount share split live in `promotion`, with `VoucherDiscountTest` and `PlatformDiscountSplitTest` (NFR 6).
- [ ] **`PromotionApi.quote(buyer, basket)` and `checkApplicable(buyer, voucherId, target)`**, per the spec. `quote` is a pure read with a fixed number of queries.
- [ ] **Migration (`cart`):**
  - `carts(id, user_id, platform_voucher_id, created_at, updated_at, created_by, updated_by, version)`, unique `(user_id)`, created on first use.
  - `cart_shop_vouchers(id, cart_id, shop_id, voucher_id, created_at, updated_at)`, unique `(cart_id, shop_id)`.
  - The foreign-key indexes the spec's Schema lists.
- [ ] **`PUT /api/v1/me/cart/platform-voucher {voucherId}` and `PUT /api/v1/me/cart/shops/{shopId}/voucher {voucherId}`:** 200 with the Cart.
  - They take the User row lock first, run `checkApplicable`, then store the voucher, replacing any earlier one.
  - A Shop with no item in the Cart: 422 `CART_SHOP_NOT_IN_CART`.
  - `promotion`'s codes pass through unchanged.
- [ ] **`DELETE` on both paths:** 200 with the Cart, and the same on a repeat. This is the deviation from api.md the spec records (F-06). Apply and remove take no `Idempotency-Key` (spec NFR 9).
- [ ] **`GET /api/v1/me/cart` additions,** computed by `quote` on selected items:
  - Per Shop: the applied voucher (`applicable`, `reason`, `savings`) and the Shop's active vouchers, each with savings or a reason.
  - Top level: the applied platform voucher and the wallet with savings.
  - Totals: `merchandiseTotal`, `shopDiscountTotal`, `platformDiscount`, `subtotal`.
  - A Shop with no selected items gives the reason `NO_SELECTED_ITEMS`.
- [ ] **Module edge:** `cart`'s `package-info` gains `promotion::api`.
- [ ] **Documents:** architecture.md's `cart` row gains `promotion::api` and the two tables, and persistence.md's ownership map gains them too.
- [ ] **OpenAPI:** the committed spec is regenerated.

**Contended writes:** none new. Cart writes are serialised by the User row lock (`CartAddRaceIT` covers the lock).

| Requirement | Test |
|---|---|
| Story 22 | `CartVoucherIT.appliesPlatformVoucherFromWallet`, `CartVoucherIT.platformVoucherNotInWalletIs422` |
| Story 23 | `CartVoucherIT.appliesShopVoucher`, `CartVoucherIT.otherShopsVoucherIs404`, `CartVoucherIT.shopNotInCartIs422` |
| Story 24 | `CartVoucherIT.secondApplyReplaces`, `CartVoucherIT.repeatApplyIsSame` |
| Story 25 | `CartVoucherIT.removeIsRepeatable` |
| Story 26 | `CartVoucherIT.ineligibleApplyIs422` (parameterised: minimum spend, not active; Cart unchanged). The usage-exhausted and already-redeemed cases need Redemptions and are tested in ticket 06 (ticket-review F-07). |
| Story 27 | `CartVoucherIT.listsCandidatesWithSavings` (selected items only) |
| Story 28 | `CartVoucherIT.appliedVoucherFlaggedWhenBelowMinSpend`, `CartVoucherIT.deselectedShopFlaggedNoSelectedItems` |
| Story 29 | `CartVoucherIT.totalsAfterDiscount` |
| NFR 6 | `VoucherDiscountTest`, `PlatformDiscountSplitTest` |
| NFR 10 / Required test: heavy read endpoint | `CartVoucherIT.fixedQueryCountAcrossShops` (`QueryCounter`) |
| Modules | `ModularityTest` (automatic) |
