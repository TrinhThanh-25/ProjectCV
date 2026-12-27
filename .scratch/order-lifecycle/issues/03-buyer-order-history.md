# 03: Buyer order history

**What to build:** a Buyer lists their Orders newest first, filters them by one status, sees a count per status, and opens an Order's detail.
- The detail has its items, totals, Address copy, the time of each step, the payment method and line status, the carrier and tracking number, and who cancelled and why.
- Expired Orders stay out of the default list and the counts.
- Another Buyer's Order looks like it doesn't exist.
- An Order stays as it was when the Address or the Product changes later.

Covers stories 11–16 (P1).

**Blocked by:** 01 (COD checkout).

**Status:** done

Spec: [Order lifecycle](../spec.md) (Endpoints, The state machine, Testing Decisions)

- [x] **`GET /api/v1/me/orders?status&cursor&size`:**
  - A `KeysetPage` of summaries ordered by `placed_at` desc, `id` desc.
  - Each summary: Order ID, Shop ID, name and Slug, status, placed time, payable, items (name, option values, image, quantity).
  - Without `status`, `EXPIRED` is left out.
  - A fixed number of queries per page; Shop names come through one `ShopApi.shops` call.
- [x] **`GET /api/v1/me/orders/counts`:** a count for every status except `EXPIRED`, zero included, in one grouped query.
- [x] **`GET /api/v1/me/orders/{id}`:**
  - The detail per story 14, including the Payment line's method and status, read through `PaymentApi.lines(orderIds)`.
  - An unknown ID or another Buyer's Order → 404 `ORDER_NOT_FOUND`.
- [x] **Test support:**
  - `OrderSupport` checks out over HTTP.
  - `OrderFixtures` builds `AWAITING_PAYMENT` and `EXPIRED` Orders, which no endpoint reaches until `momo-payment` (the only fixture that skips HTTP, per the spec).
- [x] **OpenAPI:** the committed spec is regenerated.

**Contended writes:** none.

| Requirement | Test |
|---|---|
| Story 11 | `BuyerOrderListIT.listsNewestFirstWithFields`, `BuyerOrderListIT.pagesWithCursor` |
| Story 12 | `BuyerOrderListIT.filtersByStatus`, `BuyerOrderListIT.expiredOnlyUnderItsFilter`, `BuyerOrderListIT.unknownStatusIs400` |
| Story 13 | `BuyerOrderListIT.countsEveryStatusButExpired` |
| Story 14 | `BuyerOrderDetailIT.detailHasEveryField` |
| Story 15 / NFR 2 / Required test: ownership rule | `BuyerOrderDetailIT.otherBuyersOrderAnswersLikeUnknown` (compares the bodies) |
| Story 16 | `BuyerOrderDetailIT.laterEditsDontChangeTheOrder` (Address edit, price change, Product rename) |
| NFR 3 | `BuyerOrderDetailIT.detailHasEveryField` asserts the exact field set (no Shop owner ID) |
| NFR 5 / Required test: paginated endpoint | `BuyerOrderListIT.sizeAbove100Is400`, `BuyerOrderListIT.tamperedCursorIs400` |
| NFR 11 / Required test: heavy read endpoint | `BuyerOrderListIT.queryCountIsFixed`, `BuyerOrderListIT.countsQueryCountIsFixed`, `BuyerOrderDetailIT.queryCountIsFixed` (`QueryCounter`) |
| NFR 1 / Required test: secured endpoint | `SecuredEndpointsIT` (automatic) |
