# 01: Product Slug

**What to build:** every Product gets a Slug from its name when it is created, unique across the platform and never changed by a rename, so its public page (ticket 02) has a readable address. The Seller sees it in their Product responses. Covers stories 1 and 2 (P1).

**Blocked by:** none

**Status:** ready-for-agent

Spec: [Storefront browse](../spec.md) (Product Slug)

- [ ] `ShopSlugs` moves to `shared` as `Slugs`, with the fallback word as a parameter. `ShopSlugsTest` moves with it, as `SlugsTest`, unchanged in what it checks, plus a case for the `product` fallback. `shop` calls it with `shop`. architecture.md's `shared` row names `Slugs` as a text utility.
- [ ] A new `catalog` migration: add `products.slug varchar(110)`, set it to `id::text` for existing rows, then `NOT NULL` and `uk_products_slug`.
- [ ] Product create computes the Slug (`Slugs.base(name)`, then the lowest free suffix against `slugsOfBase`) in the writer, and retries once on a `uk_products_slug` violation, like `ShopService.create`.
- [ ] Because of that catch, `POST /api/v1/seller/products` leaves `@Idempotent` and takes its `Idempotency-Key` in its writer through `IdempotencyApi.execute`, like Shop create (concurrency.md#idempotent-requests). Edit, publish and the other Product endpoints stay on `@Idempotent`. The two-paths draft ADR's "Today:" list is updated.
- [ ] `catalog`'s `package-info` allows `platform::api`, architecture.md's `catalog` row gains it, and [the draft ADR](../../../docs/adr/draft-catalog-depends-on-platform-for-idempotency.md) is committed with this ticket.
- [ ] `ProductDetailResponse` and `ProductSummaryResponse` gain `slug`. A rename never changes it.
- [ ] The committed OpenAPI spec is regenerated.

**Contended writes:** Slug uniqueness (two Products with the same name created at once)

| Requirement | Test |
|---|---|
| Story 1 | `SellerProductIT.createGivesSlugFromName`, `SellerProductIT.sameNameGetsNextSuffix` |
| Story 2 | `SellerProductIT.renameKeepsSlug` |
| Slug function | `SlugsTest` |
| Keyed create still replays and refuses (no regression from the path move) | `ProductIdempotencyIT` (unchanged), plus `ProductIdempotencyIT.keyedCreateRetriesSlugConflict` |
| Required test: contended write path | `ProductSlugRaceIT` (same name raced: every Product created, Slugs distinct) |
| New edge `catalog → platform::api` only | `ModularityTest` (edge declared), review (only the idempotency types) |
| Required test: secured endpoint, 401 | `SecuredEndpointsIT` |
