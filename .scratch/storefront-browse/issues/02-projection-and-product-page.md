# 02: Projection and Product page

**What to build:** `catalog` and `shop` publish a snapshot after every write, `storefront` is born and keeps its copy, and anyone can open a visible Product's page by its Slug. Hidden, archived or unknown Products, and the Products of a deactivated Shop, answer not found. A Seller's edits show a moment later. No stock fields yet (ticket 03). Covers stories 3–6 (P1).

**Blocked by:** 01 (the snapshot carries the Slug)

**Status:** ready-for-agent

Spec: [Storefront browse](../spec.md) (Modules and edges, Events, Storefront rules, Schema, API contract)

- [ ] `catalog::event`: `ProductChangedEvent` with the spec's fields, published in the writer after every Product, Option, Variant and Image write. `ProductRepository.lockByIdAndShopId` takes `PESSIMISTIC_FORCE_INCREMENT`, so each write bumps `version`. The Category path comes from the in-memory tree.
- [ ] `shop::event`: `ShopChangedEvent`, published on create, edit, deactivate and reactivate.
- [ ] `storefront` module: `package-info` declaring its allowed named interfaces (ADR-0037), the migration for `storefront_products`, its child tables `storefront_product_options`, `storefront_product_option_values` and `storefront_variants`, and `storefront_shops`, with the spec's indexes and `created_at`/`updated_at` on every table. One listener per event applies it with the guarded upsert; a Product snapshot that applied replaces that Product's child rows in the same transaction. A stale or repeated snapshot changes nothing and logs at DEBUG.
- [ ] `GET /api/v1/products/{slug}` (public) returns `ProductPageResponse` without `available`/`inStock`. A not-visible or unknown Slug: 404 `STOREFRONT_PRODUCT_NOT_FOUND`, the same body for both.
- [ ] The API filter chain makes the endpoint `permitAll`, security.md's public reads list it, and `SecuredEndpointsIT`'s public list gains it.
- [ ] architecture.md: `storefront` row built, with its edges; `catalog` and `shop` rows name their event. persistence.md: the ownership map gains the five tables. api.md: slug addressing moves from Planned to a rule. [The versioned-snapshots draft ADR](../../../docs/adr/draft-projection-events-are-versioned-snapshots.md) is committed with this ticket.
- [ ] The committed OpenAPI spec is regenerated.

**Contended writes:** applying a snapshot (two versions of one Product or Shop delivered at once)

| Requirement | Test |
|---|---|
| Story 3 | `ProductPageIT.publishedProductIsShown` (anonymous, waits with Awaitility) |
| Story 4 | `ProductPageIT.hiddenProductIs404`, `…archivedProductIs404`, `…unknownSlugIs404` (bodies equal) |
| Story 5 | `ProductPageIT.deactivatedShopHidesItsProducts` (and reactivation shows them again) |
| Story 6 | `ProductPageIT.sellerEditsAreShown` (rename, price, new Variant, Image order) |
| NFR 2, 3 | `ProductPageIT.unknownAndHiddenAnswerAlike`, `ProductPageIT.responseHasNoPrivateFields` |
| NFR 6: newest snapshot wins | `ProductProjectionOrderingIT.olderSnapshotIsIgnored` (its child rows too), `ShopProjectionOrderingIT.olderSnapshotIsIgnored` |
| A removed Option or Variant leaves no child row | `ProductProjectionOrderingIT.newerSnapshotReplacesChildRows` |
| Version bump on every Product write | `ProductChangedEventIT.everyWriteBumpsVersion` (Scenario: create, Option, Variant, Image, publish, hide) |
| Required test: event listener (duplicate) | `ProductProjectionOrderingIT.sameSnapshotTwiceChangesNothing`, `ShopProjectionOrderingIT.sameSnapshotTwiceChangesNothing` |
| Required test: contended write path | `ProductProjectionRaceIT` (many versions raced: the highest stays, with exactly its child rows), `ShopProjectionRaceIT` |
| Required test: heavy read endpoint (NFR 7) | `ProductPageIT.queryCountIsFixed` (`QueryCounter`) |
| Existing catalog behaviour under the forced increment | every existing catalog IT, unchanged |
| NFR 1 / Required test: secured endpoint | `SecuredEndpointsIT` (public list) |
