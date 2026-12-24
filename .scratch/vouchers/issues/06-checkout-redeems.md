# 06: Checkout redeems

**What to build:** checkout applies the Cart's vouchers:
- Each Order takes its shop discount and its Platform discount share, and pays merchandise minus discounts plus shipping.
- Each voucher used is recorded as a Redemption under the usage limit and the once-per-Buyer rule.
- The used vouchers leave the Cart.

Checkout refuses while an applied voucher no longer qualifies, or when another Buyer took its last use. Once a voucher has been redeemed, its money terms are locked.

Covers stories 30–36 and story 8 (P1).

**Blocked by:** 05 (Vouchers in the Cart).

**Status:** ready-for-agent

Spec: [Vouchers](../spec.md) (`PromotionApi.redeem`, Checkout and release flow, Schema: `voucher_redemptions` and `order`, Error codes)

- [ ] **Migration (`promotion`):** creates `voucher_redemptions` with unique `(voucher_id, user_id)` and the indexes and audit columns the spec's Schema lists.
- [ ] **Migration (`order`):**
  - `orders` gains `shop_discount`, `platform_discount` and `shop_voucher_code`.
  - `checkouts` gains `platform_voucher_code` and `platform_discount_total`.
  - The `payable` check is replaced per NFR 6. No existing migration is edited.
- [ ] **`PromotionApi.redeem`:** per voucher in id order, the guarded `used_count` increment (ADR-0029), then the Redemption insert. Its unique violation maps to `PROMOTION_ALREADY_REDEEMED`.
- [ ] **`CartApi`'s checkout read** also returns the applied vouchers and the quote.
- [ ] **Checkout refusal:** an applied voucher on a checked-out Shop, or the platform voucher, that is not applicable: 422 `ORDER_VOUCHER_INELIGIBLE` with `voucherId` and `reason`. The same applies when `redeem` refuses.
  - The whole transaction rolls back.
  - A Shop with no selected items keeps its voucher, and is ignored.
- [ ] **Lock order:** User row, platform voucher, shop vouchers by id, then Stock by Variant id.
- [ ] **Cart clearing:** removing the checked-out items also clears the platform voucher and the checked-out Shops' vouchers.
- [ ] **Responses:** Checkout, Order lists and Order details (Buyer and Seller) show the discounts and voucher codes.
- [ ] **Locked terms (story 8):**
  - A `PUT` that changes a locked term when `usedCount` > 0: 409 `PROMOTION_TERMS_LOCKED`. Re-sending the same values with a new title, a later end or a higher limit: 200.
  - A `usageLimit` below `usedCount`: 422 `PROMOTION_USAGE_LIMIT_BELOW_USED`.
  - The edit's UPDATE carries the `used_count = 0` guard for locked terms (ADR-0029).
- [ ] **Wallet:** excludes redeemed vouchers. This is 04's filter, now testable.
- [ ] **Logging:** one INFO line per Redemption.
- [ ] **Documents:**
  - concurrency.md § Vouchers: the guarded increment, the edit guard and the lock order.
  - transactions.md § Checkout: the voucher steps.
  - persistence.md: the ownership map gains `voucher_redemptions`.
- [ ] **OpenAPI:** the committed spec is regenerated.

**Contended writes:**
- N Buyers racing for the last M uses (`RedemptionRaceIT`).
- A locked-term edit racing the first Redemption (`VoucherEditRaceIT`).
- One Buyer's two checkouts are already serialised by the User row lock (`CheckoutCartRaceIT`).

| Requirement | Test |
|---|---|
| Story 30 | `CheckoutVoucherIT.ordersCarryDiscounts` |
| Story 31, NFR 6 | `CheckoutVoucherIT.payableIsNetOfDiscountsPlusShipping` (shares sum to the Checkout's discount; Payment amount = Σ payables) |
| Story 32, NFR 8 | `CheckoutVoucherIT.ineligibleVoucherRefusesAndLeavesNothing` |
| Story 33 | `CheckoutVoucherIT.lastUseTakenIs422` |
| Story 34 | `CheckoutVoucherIT.usedVouchersLeaveCart` |
| Story 35 | `CheckoutVoucherIT.deselectedShopKeepsVoucher` |
| Story 36 | `CheckoutVoucherIT.orderDetailShowsDiscounts` (Buyer and Seller), `CheckoutVoucherIT.orderListsShowPayableAfterDiscount` |
| Story 26 (the cases that need a Redemption, moved from ticket 05) | `CartVoucherIT.exhaustedApplyIs422`, `CartVoucherIT.alreadyRedeemedApplyIs422` (Cart unchanged) |
| Story 8 | `AdminVoucherIT.usedVoucherTermsAreLocked`, `AdminVoucherIT.unchangedLockedTermsAreAccepted`, `AdminVoucherIT.usageLimitBelowUsedIs422` |
| Story 11 (Seller vouchers lock the same way) | `SellerVoucherIT.usedVoucherTermsAreLocked` |
| Story 16 (redeemed excluded) | `VoucherWalletIT.redeemedVoucherLeavesWallet` |
| NFR 7 / Required test: contended write | `RedemptionRaceIT.lastUsesGoToM`, `RedemptionRaceIT.usedCountNeverExceedsLimit`, `VoucherEditRaceIT.editAgainstFirstRedemption` |
| NFR 10 | `CheckoutVoucherIT.statementsGrowOnlyPerVoucher` (`QueryCounter`) |
