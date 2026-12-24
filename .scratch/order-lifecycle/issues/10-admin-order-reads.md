# 10: Admin order reads

**What to build:** an Admin lists every Order, filtered by status, Shop and Buyer, and opens any Order's detail, which shows the Buyer's ID. Admins change nothing: there is no admin transition.

Covers stories 36–37 (P2).

**Blocked by:** 03 (Buyer order history), whose detail mapping it reuses. It can run in parallel with 05–09.

**Status:** ready-for-agent

Spec: [Order lifecycle](../spec.md) (Endpoints, Non-Functional Requirements 1, 3, 5 and 11)

- [ ] **`GET /api/v1/admin/orders?status&shopId&buyerId&page&size`:** an offset `Page` of every Order by `placed_at` desc, `id` desc, any status. A fixed number of queries per page.
- [ ] **`GET /api/v1/admin/orders/{id}`:** the detail with `buyerId`. Unknown → 404 `ORDER_NOT_FOUND`.
- [ ] **Access:** `ADMIN` only, through the existing admin chain (403 otherwise).
- [ ] **OpenAPI:** the committed spec is regenerated.

**Contended writes:** none.

| Requirement | Test |
|---|---|
| Story 36 | `AdminOrderIT.listsEveryOrderWithFilters` (status, Shop, Buyer) |
| Story 37 | `AdminOrderIT.detailHasBuyerId`, `AdminOrderIT.noTransitionEndpointExists` |
| NFR 1 | `AdminOrderIT.nonAdminIs403` |
| NFR 5 / Required test: paginated endpoint | `AdminOrderIT.sizeAbove100Is400` |
| NFR 11 / Required test: heavy read endpoint | `AdminOrderIT.queryCountIsFixed` (`QueryCounter`) |
| NFR 1 / Required test: secured endpoint | `SecuredEndpointsIT` (automatic) |
