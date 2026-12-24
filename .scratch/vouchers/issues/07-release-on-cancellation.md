# 07: Release on Cancellation

**What to build:** cancelling an Order, by its Buyer or its Seller, frees its shop voucher so the Buyer can use it again. The platform voucher comes back only when every Order of the Checkout is cancelled. A partly cancelled Checkout keeps it used, and the cancelled Order's share is not handed back.

Covers stories 37–39 (P1).

**Blocked by:** 06 (Checkout redeems).

**Status:** ready-for-agent

Spec: [Vouchers](../spec.md) (`PromotionApi`: `releaseShop`, `releasePlatform`; Checkout and release flow)

- [ ] **`PromotionApi.releaseShop(orderId)` and `releasePlatform(checkoutId)`:** delete the Redemption, then the guarded decrement (`used_count > 0`). A missing Redemption is a no-op.
- [ ] **Cancellation** (both endpoints, inside the guarded transition's transaction, only when a row changed):
  - `releaseShop` if the Order used a shop voucher.
  - Then, if the Checkout has a platform voucher: lock the Checkout row, and call `releasePlatform` if every Order of the Checkout is now cancelled.
- [ ] **Logging:** one INFO line per release (voucher ID, Order or Checkout ID, cause).
- [ ] **Documents:** concurrency.md and transactions.md gain the release rules and the Checkout-row lock.

**Contended writes:**
- Two cancels of one Checkout's last two Orders release the platform voucher exactly once.
- A release racing another Buyer's Redemption of the last use never takes `used_count` below 0 or above the limit.

Both: `VoucherReleaseRaceIT`.

| Requirement | Test |
|---|---|
| Story 37 | `VoucherReleaseIT.buyerCancelFreesShopVoucher`, `VoucherReleaseIT.sellerCancelFreesShopVoucher` (`usedCount` −1; the same Buyer redeems it again) |
| Story 38 | `VoucherReleaseIT.allOrdersCancelledFreesPlatformVoucher` (back in the wallet) |
| Story 39 | `VoucherReleaseIT.partialCancelKeepsPlatformVoucherUsed` (voided amount = payable) |
| NFR 8 | `VoucherReleaseIT.releaseCommitsWithCancellation` |
| NFR 7 / Required test: contended write | `VoucherReleaseRaceIT.twoCancelsReleaseOnce`, `VoucherReleaseRaceIT.releaseAgainstLastUseRedemption` |
