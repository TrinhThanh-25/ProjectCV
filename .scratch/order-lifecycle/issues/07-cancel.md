# 07: Buyer and Seller cancel

**What to build:** a Buyer cancels an Order the Seller hasn't confirmed, optionally with a reason and a note. A Seller cancels an Order they haven't shipped, with a required reason. Cancelling returns the stock to available and voids the COD Payment line. The other Orders of the Checkout are untouched. Once it's too late, cancel answers 409.

Covers stories 27–30 (P1).

**Blocked by:** 05 (Order confirmation and Shipping). It does not need 06.

Its tests read results through the Seller's Order detail (04), so it doesn't depend on 03.

**Status:** ready-for-agent

Spec: [Order lifecycle](../spec.md) (The state machine: cancellation reasons, Endpoints, Interfaces `order` calls in `payment`)

- [ ] **`POST /api/v1/me/orders/{id}/cancel {reason?, note?}`:** 204.
  - `AWAITING_CONFIRMATION` → `CANCELLED`, cancelled by `BUYER`.
  - Reason one of `CHANGED_MIND`, `ORDERED_BY_MISTAKE`, `FOUND_CHEAPER`, `OTHER`; note up to 500 characters.
- [ ] **`POST /api/v1/seller/orders/{id}/cancel {reason, note?}`:** 204.
  - From `AWAITING_CONFIRMATION` or `CONFIRMED`, cancelled by `SELLER`.
  - Reason required: `OUT_OF_STOCK`, `CANNOT_SHIP_TO_ADDRESS`, `BUYER_REQUEST`, `OTHER`.
- [ ] **Side effects** (through 05's guarded transition, only when a row changed):
  - `InventoryApi.release(orderId)`: `ACTIVE` → `RELEASED`, `reserved` back to `available`, guarded by status, with a `StockChangedEvent` per Variant.
  - `PaymentApi.voidLine(orderId)`: `UNPAID` → `VOIDED`.
- [ ] **Optional `Idempotency-Key`** on both endpoints. A repeat is 204 with no change.
- [ ] **Documents:** the `inventory` row of `architecture.md` names `release`.
- [ ] **OpenAPI:** the committed spec is regenerated.

**Contended writes:**
- Seller confirm racing a Buyer cancel.
- Seller ship racing a Seller cancel.
- Parallel cancels, which must release once.

All three: `OrderTransitionRaceIT`.

| Requirement | Test |
|---|---|
| Story 27 | `OrderCancelIT.buyerCancelsBeforeConfirmation` (status, `BUYER`, reason, line `VOIDED`, available restored) |
| Story 28 | `OrderCancelIT.sellerCancelsConfirmedOrder`, `OrderCancelIT.sellerWithoutReasonIs400` |
| Story 29 | `OrderCancelIT.buyerCancelAfterConfirmIs409`, `OrderCancelIT.sellerCancelAfterShipIs409` |
| Story 30 | `OrderCancelIT.siblingOrdersAreUntouched` |
| Another Buyer's or Shop's Order | `OrderCancelIT.othersOrderIs404` (required test: ownership rule) |
| NFR 8 / Required test: contended write | `OrderTransitionRaceIT.confirmRacingBuyerCancelAppliesOne`, `OrderTransitionRaceIT.shipRacingSellerCancelAppliesOne`, `OrderTransitionRaceIT.parallelCancelsReleaseOnce` |
| NFR 9 / Required test: idempotent endpoint replay | `OrderTransitionIdempotencyIT.buyerCancelReplays`, `OrderTransitionIdempotencyIT.sellerCancelReplays` |
