# 05: Admin Shop list and detail

**What to build:** an Admin sees every Shop on the platform. They see a list, newest first, with pages, filtered by part of the name and by status, and a Shop's detail with its owner's User ID, which they can open through the admin user detail. Suspending a Shop is planned for later. Covers stories 26–30 (P2).

**Blocked by:** 03 (it can set up an `INACTIVE` Shop directly in the database. It runs after 04 only because both edit the same Shop classes.)

**Status:** ready-for-agent

Spec: [Seller shop](../spec.md) (API contract)

- [ ] `GET /api/v1/admin/shops` in `shop`'s `web.admin`. It uses offset pagination (`page`, `size` default 20, maximum 100), and only `createdAt` is on the sort whitelist, with `createdAt,desc` the default. `name` is a part match that ignores case, and `status` must match exactly. Each item is `{ id, name, slug, status, ownerId, createdAt }`.
- [ ] `GET /api/v1/admin/shops/{id}` returns the Shop view plus `ownerId`, or 404 `SHOP_NOT_FOUND`. It doesn't include the owner's email, so there is no new call to `identity`.
- [ ] Both endpoints need `ADMIN`.
- [ ] The list and the detail each run a constant number of queries, whatever the page size.
- [ ] The committed OpenAPI spec is regenerated.

**Contended writes:** none (read-only)

| Requirement | Test |
|---|---|
| Story 26 | `AdminShopListIT.newestFirstWithPages` |
| Story 27 | `AdminShopListIT.filtersByNameAndStatus` |
| Story 28 | `AdminShopDetailIT.showsProfileStatusAndOwner` |
| Story 29 | `AdminShopDetailIT.unknownIdIs404` |
| Story 30 | `AdminShopListIT.sellerAndBuyerAre403`, `AdminShopDetailIT.sellerAndBuyerAre403` |
| NFR: constant queries | `AdminShopListIT.listRunsConstantQueries`, `AdminShopDetailIT.detailRunsConstantQueries` (`QueryCounter`) |
| Required test: paginated endpoint | `AdminShopListIT.sizeLimitAndSortWhitelist` |
| Required test: secured endpoint, 401 | `SecuredEndpointsIT` |
