# 04: Seller order reads

**What to build:** a Seller lists their Shop's Orders newest first, filtered by status, sees a count per status, and opens an Order's detail with the recipient's name, phone and address so they can ship it.
- Another Shop's Order looks like it doesn't exist.
- Orders that aren't paid yet (`AWAITING_PAYMENT`, `EXPIRED`) never show.
- A Seller without a Shop gets `SHOP_NOT_FOUND`.

Covers stories 17–20 (P1).

**Blocked by:** 01 (COD checkout). It can run in parallel with 02 and 03. If it lands after 03, it reuses 03's `OrderSupport`, `OrderFixtures` and detail mapping; if before, it adds them and 03 reuses them.

**Status:** done

Spec: [Order lifecycle](../spec.md) (Endpoints, Modules and edges, ADR-0017)

- [x] **Shop resolution:** every Seller endpoint resolves the caller's Shop through `ShopApi.sellerShop` (ADR-0017). No Shop → 404 `SHOP_NOT_FOUND`.
- [x] **`GET /api/v1/seller/orders?status&page&size`:**
  - An offset `Page` of that Shop's Orders by `placed_at` desc, `id` desc.
  - `AWAITING_PAYMENT` and `EXPIRED` are never returned, even when asked for by `status`.
  - A fixed number of queries per page.
- [x] **`GET /api/v1/seller/orders/counts`:** a count per status except `AWAITING_PAYMENT` and `EXPIRED`.
- [x] **`GET /api/v1/seller/orders/{id}`:**
  - Items, totals, recipient copy, step times, payment method and line status, carrier, tracking number, cancellation.
  - An unknown ID, another Shop's Order, or an Order in `AWAITING_PAYMENT` or `EXPIRED` → 404 `ORDER_NOT_FOUND`.
  - Never the Buyer's User ID or email.
- [x] **OpenAPI:** the committed spec is regenerated.

**Contended writes:** none.

| Requirement | Test |
|---|---|
| Story 17 | `SellerOrderListIT.listsOwnShopNewestFirst`, `SellerOrderListIT.filtersByStatus` |
| Story 18 | `SellerOrderListIT.countsLeaveOutUnpaidStatuses` |
| Story 19 | `SellerOrderDetailIT.detailHasRecipientCopy` |
| Story 20 / NFR 2 / Required test: ownership rule | `SellerOrderDetailIT.otherShopsOrderAnswersLikeUnknown`, `SellerOrderListIT.unpaidOrdersNeverShow`, `SellerOrderDetailIT.unpaidOrderIs404` |
| NFR 1 | `SellerOrderListIT.buyerWithoutSellerRoleIs403`, `SellerOrderListIT.sellerWithoutShopIs404` |
| NFR 3 | `SellerOrderDetailIT.detailHasRecipientCopy` asserts the exact field set (no Buyer ID or email) |
| NFR 5 / Required test: paginated endpoint | `SellerOrderListIT.sizeAbove100Is400` (also an unknown status) |
| NFR 11 / Required test: heavy read endpoint | `SellerOrderListIT.queryCountIsFixed` (list and counts), `SellerOrderDetailIT.queryCountIsFixed` (`QueryCounter`) |
| NFR 1 / Required test: secured endpoint | `SecuredEndpointsIT` (automatic) |
