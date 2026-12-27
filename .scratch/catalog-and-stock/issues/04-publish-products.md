# 04: Publish Products

**What to build:** a Seller publishes a Product once it has a Variant and an Image and their Shop is active, so Buyers can find it. A refused publish says what is missing. Publishing again is harmless, and the first publication time is set once. A published Product can't lose its last Image. Covers stories 23–27 (P1).

**Blocked by:** 03 (a Product needs a Variant to be published)

**Status:** ready-for-agent

Spec: [Catalog and stock](../spec.md) (Product rules, API contract)

- [ ] `CatalogErrorCode` adds `CATALOG_PRODUCT_NOT_PUBLISHABLE` (409) and `CATALOG_ACTIVE_PRODUCT_NEEDS_IMAGE` (422).
- [ ] `POST /api/v1/seller/products/{id}/publish`: under the Product row lock, checks in order at least one Variant, at least one Image, and `SellerShop.active`, and refuses with `CATALOG_PRODUCT_NOT_PUBLISHABLE` whose `detail` names the first one missing. Sets `ACTIVE`, and `first_published_at` from the injected `Clock` only `WHERE first_published_at IS NULL`. Returns 200 with the detail. Already `ACTIVE`: 200, unchanged.
- [ ] `PUT /{id}` on an `ACTIVE` Product with `imageIds: []` returns 422 `CATALOG_ACTIVE_PRODUCT_NEEDS_IMAGE`, nothing changed.
- [ ] Publishing logs the Product ID and Shop ID at INFO.
- [ ] The committed OpenAPI spec is regenerated.

**Contended writes:** first publication time (`first_published_at`, set once)

| Requirement | Test |
|---|---|
| Stories 23, 26 | `ProductPublishIT.publishSetsActiveAndFirstPublication` (test `Clock`) |
| Story 24 | `ProductPublishIT.notPublishableWithoutVariant`, `…WithoutImage`, `…WhileShopInactive` (status stays `HIDDEN`, `detail` names the reason) |
| Story 25 | `ProductPublishIT.republishKeepsFirstPublication` |
| Story 27 | `ProductPublishIT.activeProductCannotLoseLastImage`, `ProductPublishIT.hiddenProductMayHaveNoImages` |
| Story 10 (publish) / Required test: ownership rule | `ProductPublishIT.otherShopsProductIs404` |
| NFR: first publication under concurrency | `PublishRaceIT` |
| Required test: contended write path | `PublishRaceIT` |
| Required test: secured endpoint, 401 | `SecuredEndpointsIT` |
