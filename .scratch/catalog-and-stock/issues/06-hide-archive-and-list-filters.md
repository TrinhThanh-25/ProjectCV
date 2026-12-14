# 06: Hide, archive, list filters and Shop status

**What to build:** a Seller hides a published Product and publishes it again later, or archives one for good, after which it can be read but never changed. The Seller filters their list by status and searches it by name. While their Shop is deactivated they keep building Products but can't publish, and deactivating the Shop leaves their Products' statuses alone. Covers stories 33–39 (P2).

**Blocked by:** 04 (hide and archive act on published Products), 05 (the archived test covers 05's Option and Variant writes, and both edit the Product service and controller)

**Status:** ready-for-agent

Spec: [Catalog and stock](../spec.md) (Product rules, API contract)

- [ ] `CatalogErrorCode` adds `CATALOG_PRODUCT_ARCHIVED` (409).
- [ ] `POST /{id}/hide` (from `ACTIVE`) and `POST /{id}/archive` (from `HIDDEN` or `ACTIVE`), under the Product row lock, each returning 200 with the detail. Repeating the current status: 200, unchanged. Re-publishing a hidden Product keeps `first_published_at`.
- [ ] Every write to an `ARCHIVED` Product returns 409 `CATALOG_PRODUCT_ARCHIVED`: `PUT /{id}`, `publish`, `hide`, every Option and Variant write, and setting on-hand. Reads still work. One check after the Product row lock covers them all.
- [ ] Archiving logs the Product ID and Shop ID at INFO.
- [ ] The list gains `status` (exact `ACTIVE`/`HIDDEN`/`ARCHIVED`, else 400) and `name` (case-insensitive part match, 1–200 characters after trimming).
- [ ] No change to `shop`: a deactivated Shop already reaches `catalog` as `SellerShop.active = false`, and its deactivation touches no Product.
- [ ] The committed OpenAPI spec is regenerated.

**Contended writes:** none (status actions are unguarded sets under the Product row lock; the archived check runs after the lock)

| Requirement | Test |
|---|---|
| Story 33 | `ProductStatusIT.hideThenPublishAgainKeepsFirstPublication` |
| Stories 34, 35 | `ProductStatusIT.archivedProductRejectsEveryWrite` (`PUT`, Option and Variant writes, stock, `publish`, `hide`; `GET` still 200) |
| Story 36 | `ProductStatusIT.repeatedHideAndArchiveAreNoOps` |
| Story 37 | `SellerProductListIT.filtersByStatusAndName`, `SellerProductListIT.unknownStatusIs400` |
| Story 38 | `ProductStatusIT.inactiveShopCanEditButNotPublish` |
| Story 39 | `ProductStatusIT.shopDeactivationLeavesProductsActive` |
| Story 10 (hide, archive) / Required test: ownership rule | `ProductStatusIT.otherShopsProductIs404` |
| Required test: secured endpoint, 401 | `SecuredEndpointsIT` |
