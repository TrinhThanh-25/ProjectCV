# ADR (draft): Review eligibility is recorded from OrderCompletedEvent, not asked of `order`

- Status: Accepted
- Date: 2026-12-24
- Decided in: [reviews](../../.scratch/reviews/spec.md) grilling, Q9 and Q13.

## Context
A Buyer may review an Order item only once its Order is `COMPLETED`, and only during the Review window, the 30 days after completion. The same rule builds the Pending reviews list. `review` may depend on `order` (architecture.md#modules), so it could ask `order` each time. `order` has no `*Api` today, though, and `OrderCompletedEvent` carried only `orderId`, `shopId` and each item's Variant, Product and quantity.

## Decision
- `review` listens to `OrderCompletedEvent` and records one reviewable Order item per item. Each record holds the Buyer, Shop, Product, Variant, the Order item's snapshot (product name, option values, Image ID) and the Review window's end. The listener is idempotent, keyed on the Order item ID.
- Eligibility checks, the Pending reviews list and My reviews' product display read only these records. `review` makes no synchronous call to `order` and none to `catalog`.
- `OrderCompletedEvent` gains `buyerId` and `completedAt`, and each item gains `orderItemId`, `productName`, `optionValues` and `imageId`. All of these are added fields (architecture.md#cross-module-communication).
- The edge `review → order` stays, because Spring Modulith counts a listener as a dependency. The edge `review → catalog` is removed.

## Rejected alternatives
- **A new `OrderApi` called on every write and list:** puts `order` on every review request and adds a cross-module query for Pending reviews, which joins Order items with reviews across two modules. It would also make `review` show today's product name instead of what was bought.
- **`review` calls `catalog` for display data:** shows the current Product rather than the purchased one, and adds an edge for reads alone.

## Consequences
- Delivery is asynchronous, so a just-completed Order item can be briefly missing from Pending reviews, and a create can briefly answer 404 `REVIEW_ORDER_ITEM_NOT_FOUND`. This is accepted: a Buyer can retry.
- The window's end is fixed when the event is handled, from the `completedAt` the event carries, so a late delivery doesn't extend it. Changing the configured window later doesn't move the deadline of items already recorded.
- An Order that never completes (cancelled, expired) never reaches `review`, so nothing has to be removed.
- A backfill is needed only if `review` is ever added to an environment that already has completed Orders. The rebuild is greenfield, so there is none now.
