# 01: Reviewable Order items and Pending reviews

**What to build:** once an Order is completed, by Confirm receipt or by Auto-completion, each of its Order items shows in its Buyer's Pending reviews for 30 days.
- The `review` module is born. It records a reviewable Order item for each item of every `OrderCompletedEvent`.
- `GET /api/v1/me/pending-reviews` lists the caller's reviewable Order items whose window is still open, soonest deadline first, a page at a time.

Covers stories 1–7 (P1), plus NFR 1 (scoping), NFR 3 (`size`), NFR 5, NFR 8 (listener), NFR 9 and NFR 10.

**Blocked by:** None (can start immediately once `feat/reviews` is cut from `feat/marketplace-foundation`).

**Status:** ready-for-agent

Spec: [Reviews](../spec.md) (Implementation Decisions: Modules and edges, Reviewable Order items, Schema)

- [ ] **Event:** `OrderCompletedEvent` gains `buyerId` and `completedAt`, and each item gains `orderItemId`, `productName`, `optionValues` and `imageId`, all as added fields. The two completing transitions fill them from the Order and its Order items.
- [ ] **Module:** `review` is declared with the edges `order::event` and `platform::api`. The others arrive with the tickets that use them. `ModularityTest` passes.
- [ ] **Listener:** an `@ApplicationModuleListener` inserts one `reviewable_items` row per item, its `id` being the Order item ID, with `ON CONFLICT (id) DO NOTHING`. The window end is `completedAt + marketplace.review.window` (default `P30D`), a property bound in `review`'s config.
- [ ] **Migration:** in `db/migration/review/`, creating no schema (persistence.md): `reviewable_items` (`id` primary key = the Order item ID, `product_name varchar(200)`) and its `(buyer_id, window_ends_at, id)` index.
- [ ] **List:** `GET /api/v1/me/pending-reviews` returns each item's Order item ID, Order ID, Product ID, product name, option values, Image URL (derived, ADR-0030), completion time and window end. It keysets on `(window_ends_at, id)`, `size` defaults to 20 and is capped at 100, and it shows only items with no review whose window end is after now (the review table arrives in 02, so until then "no review" is always true).
- [ ] **Documents:**
  - `CONTEXT.md`: **Review** and **Pending review** reworded; **Review window**, **Product rating** and **Shop rating** added ([reviews-decisions.md](../reviews-decisions.md)).
  - The draft ADR moves from this folder to `docs/adr/`, and its "Decided in" link resolves.
  - architecture.md: the `review` row is built, its edges drop `catalog`, and admin hiding moves to Planned. The `order` row names the new `OrderCompletedEvent` fields and its listener in `review`.
  - persistence.md: the table ownership map gains `review` with `reviewable_items`.
  - open-decisions.md: OD-12's review eligibility window is resolved (30 days after completion).
- [ ] **OpenAPI:** the committed spec is regenerated.

**Contended writes:** none. The listener's insert is idempotent by its primary key.

| Requirement | Test |
|---|---|
| Story 1 | `PendingReviewListIT.confirmReceiptListsEveryOrderItem` (Awaitility, every field asserted) |
| Story 2 | `PendingReviewListIT.autoCompletionListsOrderItems` |
| Story 3 | `PendingReviewListIT.shippedAndCancelledOrdersListNothing` |
| Story 4 / Required test: paginated endpoint | `PendingReviewListIT.soonestDeadlineFirstAcrossPages`, `PendingReviewListIT.sizeAbove100Is400`, `PendingReviewListIT.tamperedCursorIs400` |
| Story 5 / NFR 5 | `PendingReviewListIT.itemLeavesWhenWindowCloses` (`TestClock`: 30 days minus 1 minute is listed, plus 1 minute is gone) |
| Story 6 / NFR 1 / Required test: ownership rule | `PendingReviewListIT.anotherBuyerSeesNone` |
| Story 7 | `PendingReviewListIT.newUserGetsEmptyList` |
| NFR 8 / Required test: event listener | `ReviewableItemListenerIT.sameEventTwiceRecordsOnce` (direct event) |
| NFR 9 / Required test: heavy read endpoint | `PendingReviewListIT.queryCountIsFixed` (`QueryCounter`) |
| NFR 2 / Required test: secured endpoint | `SecuredEndpointsIT` (no change) |
