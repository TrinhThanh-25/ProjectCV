# 06: Confirm receipt

**What to build:** a Buyer confirms they received a shipped Order, which completes it. Its COD Payment line counts as collected (`PAID`), and an `OrderCompletedEvent` is published for the later consumers (sold count, recommendations). Before Shipping it answers 409, and repeating it answers 204 and changes nothing.

Covers stories 25–26 (P1).

**Blocked by:** 05 (Order confirmation and Shipping).

Its tests read results through the Seller's Order detail (04), so it doesn't depend on 03.

**Status:** ready-for-agent

Spec: [Order lifecycle](../spec.md) (The state machine, Events, Interfaces `order` calls in `payment`)

- [ ] **`POST /api/v1/me/orders/{id}/confirm-receipt`:** 204.
  - `SHIPPED` → `COMPLETED` through 05's guarded transition.
  - Another Buyer's Order → 404.
  - Optional `Idempotency-Key`.
- [ ] **`PaymentApi.collect(orderId)`:** a COD line `UNPAID` → `PAID` with `paid_at`, guarded by status.
- [ ] **`OrderCompletedEvent(orderId, shopId, items(variantId, productId, quantity))`** in `order::event`, published only when the transition changed a row. It has no listener yet.
- [ ] **Documents:** `architecture.md`'s `order` row names `order::event` and the event.
- [ ] **OpenAPI:** the committed spec is regenerated.

**Contended writes:** parallel confirm receipts of one Order (the status guard): `OrderTransitionRaceIT`.

| Requirement | Test |
|---|---|
| Story 25 | `ConfirmReceiptIT.completesAndCollects` (status, completed time, line `PAID`), `ConfirmReceiptIT.publishesOrderCompleted` (published events) |
| Story 26 | `ConfirmReceiptIT.beforeShippingIs409`, `ConfirmReceiptIT.repeatIs204WithOneEvent` |
| Another Buyer's Order | `ConfirmReceiptIT.otherBuyersOrderIs404` (required test: ownership rule) |
| NFR 8 / Required test: contended write | `OrderTransitionRaceIT.parallelConfirmReceiptsCompleteOnce` |
| NFR 9 / Required test: idempotent endpoint replay | `OrderTransitionIdempotencyIT.confirmReceiptReplays` |
