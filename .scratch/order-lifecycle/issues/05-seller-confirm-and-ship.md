# 05: Seller confirm and ship

**What to build:** a Seller confirms an Order awaiting confirmation, then ships it with an optional carrier name and tracking number. Shipping takes the goods out of the Seller's On-hand quantity. Out-of-order actions answer 409, and repeating an action answers 204 and changes nothing.

Covers stories 21–24 (P1). It also builds the `Order` state machine and the guarded transition that 06, 07 and 08 reuse.

**Blocked by:** 04 (Seller order reads).

**Status:** ready-for-agent

Spec: [Order lifecycle](../spec.md) (The state machine, Endpoints, Modules and edges: `InventoryApi.commit`)

- [ ] **State machine:**
  - The `Order` entity holds the spec's full transition table, MoMo rows included, and rejects any other pair.
  - `OrderErrorCode` gains `ORDER_NOT_FOUND` (if 03 hasn't added it) and `ORDER_INVALID_TRANSITION` (409).
- [ ] **Guarded transition:**
  - Each transition is one conditional UPDATE guarded by the expected status (concurrency.md, ADR-0029), setting the step's timestamp from the `Clock`.
  - Its side effects run only when a row changed.
  - Otherwise the Order is reloaded: 204 if it already has the target status, else 409.
- [ ] **`POST /api/v1/seller/orders/{id}/confirm`:** 204. `AWAITING_CONFIRMATION` → `CONFIRMED`.
- [ ] **`POST /api/v1/seller/orders/{id}/ship {carrierName?, trackingNumber?}`:** 204.
  - `CONFIRMED` → `SHIPPED`, storing both values (each up to 100 characters).
  - A repeat keeps the first values.
- [ ] **`InventoryApi.commit(orderId)`:** the Order's `ACTIVE` Reservations become `COMMITTED`, and `reserved` drops by their quantity (On-hand drops, available is unchanged). Guarded by status, so a repeat changes nothing. Publishes `StockChangedEvent` per Variant, as `setOnHand` does.
- [ ] **Optional `Idempotency-Key`** on both endpoints (`@Idempotent`, concurrency.md).
- [ ] **Logging:** one INFO line per transition (Order ID, from, to, actor role).
- [ ] **Documents:** the `inventory` row of `architecture.md` names `commit`.
- [ ] **OpenAPI:** the committed spec is regenerated.

**Contended writes:** the status guard of confirm and ship on one Order: `OrderTransitionRaceIT`.

| Requirement | Test |
|---|---|
| Story 21 | `SellerOrderTransitionIT.confirmMovesToConfirmed` |
| Story 22 | `SellerOrderTransitionIT.shipStoresCarrierAndTracking`, `SellerOrderTransitionIT.shipWithoutDetailsIsAllowed` |
| Story 23 | `SellerOrderTransitionIT.shippingLowersOnHand` (On-hand 5 → 3, available unchanged) |
| Story 24 | `SellerOrderTransitionIT.shipBeforeConfirmIs409`, `SellerOrderTransitionIT.repeatedShipIs204AndKeepsFirstValues` |
| Another Shop's Order | `SellerOrderTransitionIT.otherShopsOrderIs404` (required test: ownership rule) |
| State machine (seam 3) | `OrderTest.everyStatusAndActionPair` |
| NFR 8 / Required test: contended write | `OrderTransitionRaceIT.parallelConfirmsApplyOnce`, `OrderTransitionRaceIT.parallelShipsCommitStockOnce` |
| NFR 9 / Required test: idempotent endpoint replay | `OrderTransitionIdempotencyIT.confirmReplays`, `OrderTransitionIdempotencyIT.shipReplays` |
| NFR 13 | Review |
