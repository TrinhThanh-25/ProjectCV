# 01: Storefront IDs

**What to build:** the public product page, product card and shop page carry the Product's and Shop's IDs, so a client can save or follow what the Buyer is looking at. Every field is only added; nothing else on the pages changes.

Covers story 10 (P1).

**Blocked by:** none in this spec. Needs [Storefront browse](../../storefront-browse/spec.md) ticket 04 (the shop page) merged. Can run in parallel with 02.

**Status:** ready-for-agent

Spec: [Wishlist and follows](../spec.md) (Modules and edges, API)

- [ ] **Product page** (`GET /api/v1/products/{slug}`): gains `id` and `shop.id`.
- [ ] **Product card** (`GET /api/v1/products`): gains `id` and `shop.id`.
- [ ] **Shop page** (`GET /api/v1/shops/{slug}`): gains `id`.
- [ ] The IDs come from `storefront`'s own projections. No new edge, no migration.
- [ ] **OpenAPI:** the committed spec is regenerated.

**Contended writes:** none.

| Requirement | Test |
|---|---|
| Story 10 | `StorefrontIdsIT.productPageCarriesIds`, `StorefrontIdsIT.productCardCarriesIds`, `StorefrontIdsIT.shopPageCarriesId` (each equal to the IDs from the Seller endpoints) |
