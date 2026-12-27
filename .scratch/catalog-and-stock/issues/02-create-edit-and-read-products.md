# 02: Create, edit and read my Products

**What to build:** a Seller creates Products in their Shop with a name, an optional description, a leaf Category and up to nine ordered Images. A new Product starts `HIDDEN`. The Seller lists their Products newest first, opens one, and replaces its name, description, Category and Images. Another Shop's Product looks as if it doesn't exist, a Seller with no Shop is told so, and a non-Seller is refused. Covers stories 2–12 (P1).

**Blocked by:** 01 (the `catalog` module and the Category tree)

**Status:** ready-for-agent

Spec: [Catalog and stock](../spec.md) (Modules and edges, Product rules, Schema, API contract)

- [ ] `shop` gains its first public types: `ShopId` (a `TypedId`) in a new named interface `shop::id`, and `ShopApi.sellerShop(UserId)` returning `SellerShop(ShopId id, boolean active)` in `shop::api`, or throwing `SHOP_NOT_FOUND`. `active` is `status == ACTIVE`. The `Shop` entity's ID becomes `ShopId` only if that is needed; otherwise the API wraps the UUID.
- [ ] `catalog`'s `package-info` adds `media::api` (to check Images), `identity::api` (`CurrentUserApi`, how every module reads the caller), `identity::id`, `shop::api` and `shop::id` (the caller's Shop). architecture.md's `catalog` and `shop` rows change in the same commit, with these one-line reasons.
- [ ] Migration in the `catalog` folder: `products` (with `status` check `ACTIVE`/`HIDDEN`/`ARCHIVED`, `first_published_at`, auditing columns and `version`, index `(shop_id, created_at DESC)`) and `product_images` (PK `(product_id, position)`, unique `(product_id, image_id)`), as in the spec's Schema. Both join persistence.md's ownership map and `TableOwnershipTest`. persistence.md's business status line already lists the product statuses.
- [ ] `CatalogErrorCode` with `CATALOG_PRODUCT_NOT_FOUND` (404) and `CATALOG_CATEGORY_NOT_USABLE` (422). Later tickets add their codes.
- [ ] `POST /api/v1/seller/products` returns 201 with the detail, `status: HIDDEN`. Validation per the spec's Limits row (name, description, 0–9 Images, no repeats). The Category must exist and be a leaf. Images are checked with `MediaApi.requireUsable` in the same transaction.
- [ ] `PUT /api/v1/seller/products/{id}`: full replace of `name`, `description`, `categoryId`, `imageIds`. Omitted `description` clears it, omitted `imageIds` is `[]`. The Image rows are replaced as a whole. The write locks the Product row first, scoped to the caller's Shop.
- [ ] `GET /api/v1/seller/products/{id}`: the detail `{ id, name, description, categoryId, status, images, options, variants, firstPublishedAt, createdAt, updatedAt }`, with `options` and `variants` empty until ticket 03.
- [ ] `GET /api/v1/seller/products`: offset page of `{ id, name, status, image, variantCount, createdAt, firstPublishedAt }`, newest first, sort whitelist `createdAt,asc|desc`. Filters arrive in ticket 06.
- [ ] Every endpoint resolves the Shop through `ShopApi` from the caller and scopes every Product read to it: another Shop's Product is 404 `CATALOG_PRODUCT_NOT_FOUND`.
- [ ] Creating a Product logs the Product ID and Shop ID at INFO.
- [ ] `SellerSupport` (or a new `CatalogSupport`) gains "create a Product". The committed OpenAPI spec is regenerated.

**Contended writes:** none (no limit, uniqueness or status guard yet; the Product row lock is introduced here and raced from ticket 03)

| Requirement | Test |
|---|---|
| Stories 2, 3, 7 | `SellerProductIT.createsHiddenProductAndReadsIt` |
| Story 4 | `SellerProductIT.unknownOrNonLeafCategoryIs422` |
| Story 5 | `SellerProductIT.invalidInputIsRejectedAtEachBoundary` (`POST` and `PUT`) |
| Story 6 | `SellerProductIT.unusableImageIs422` (another User's, `PENDING`, unknown; `POST` and `PUT`) |
| Story 8 | `SellerProductListIT.listsOwnProductsNewestFirst` |
| Story 9 | `SellerProductIT.putReplacesEditableFields` |
| Story 10 / Required test: ownership rule | `SellerProductIT.otherShopsProductIs404` |
| Story 11 | `SellerProductIT.sellerWithoutShopGetsShopNotFound` |
| Story 12 | `SellerProductIT.buyerWithoutSellerIs403` |
| Required test: paginated endpoint | `SellerProductListIT.sizeLimitAndSortWhitelist` |
| NFR: constant queries on list and detail | `SellerProductListIT.listRunsConstantQueries`, `SellerProductIT.detailRunsConstantQueries` (`QueryCounter`) |
| Required test: secured endpoint, 401 | `SecuredEndpointsIT` |
| Architecture: new edges and tables | `ModularityTest`, `TableOwnershipTest` |
