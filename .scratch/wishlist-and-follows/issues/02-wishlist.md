# 02: Wishlist

**What to build:** `engagement` is born. A Buyer saves a visible Product to their Wishlist, removes it, checks whether it is saved, and lists the Wishlist newest first with each item's current details and a `purchasable` flag.
- Saving again and removing what isn't there always answer 204.
- A hidden, archived, unknown or inactive-Shop Product answers like an unknown one.
- Items that can't be bought any more stay, flagged with a reason.

Covers stories 1–9 (P1).

**Blocked by:** none in this spec. Needs [Cart](../../cart/spec.md) ticket 01 (`CatalogApi`, `ShopApi.shops`, `InventoryApi.available`) merged. Not blocked by 01: tests take Product IDs from the Seller endpoints.

**Status:** ready-for-agent

Spec: [Wishlist and follows](../spec.md) (Modules and edges, Wishlist rules, API, Error codes, Schema)

- [ ] **Module:** `engagement` with its `package-info` edges: `shared`, `identity::api`, `identity::id`, `catalog::api`, `shop::api`, `shop::id`, `inventory::api` (ADR-0037). `EngagementErrorCode` with `ENGAGEMENT_PRODUCT_NOT_FOUND` (404).
- [ ] **`CatalogApi.wishlistProducts(productIds)`:** a `WishlistProduct` per known ID (Product ID, `ShopId`, name, Slug, active, first Image ID or null, min and max price or null, Variant IDs), in one fixed set of queries.
- [ ] **Migration** `db/migration/engagement`: `wishlist_items` with its unique key, indexes and two foreign keys without cascade.
- [ ] **`PUT /api/v1/me/wishlist/products/{productId}`:** 204.
  - An existing row answers 204 before any visibility check.
  - Otherwise the Product must exist and be `ACTIVE`, with an active Shop, else 404.
  - Insert with `ON CONFLICT DO NOTHING`, `created_at` from the `Clock`.
- [ ] **`DELETE /api/v1/me/wishlist/products/{productId}`:** 204. The row is hard-deleted if present.
- [ ] **`GET /api/v1/me/wishlist/products/{productId}`:** `{saved}`, whatever the Product's status. An unknown ID → `false`.
- [ ] **`GET /api/v1/me/wishlist?cursor&size`:** `KeysetPage<WishlistItem>` by `created_at` desc, ID desc.
  - One batch call each to `wishlistProducts`, `shops` and `available` per page.
  - `purchasable`/`unavailableReason`: `PRODUCT_UNAVAILABLE`, `SHOP_UNAVAILABLE`, `OUT_OF_STOCK` (no Variant with available > 0), first that applies.
- [ ] **Documents:** architecture.md `engagement` row built, with its edges and a reason each; `catalog` row names `wishlistProducts`. persistence.md ownership map gains `engagement → wishlist_items`, and Wishlist items join the hard-deleted rows.
- [ ] **OpenAPI:** the committed spec is regenerated.

**Contended writes:** saving one Product (uniqueness of `(user_id, product_id)`): `WishlistAddRaceIT`.

| Requirement | Test |
|---|---|
| Story 1 | `WishlistAddIT.savesProduct` |
| Story 2 | `WishlistAddIT.savingAgainChangesNothing`, `WishlistAddIT.savingAgainAfterHidingIs204` |
| Story 3 / NFR 2 | `WishlistAddIT.hiddenArchivedInactiveShopAndUnknownAnswerTheSame404` (compares the bodies) |
| Story 4 / NFR 11 | `WishlistRemoveIT.removesItem` (no row left), `WishlistRemoveIT.removingAbsentIs204` |
| Story 5 | `WishlistListIT.listsNewestFirstWithFields`, `WishlistListIT.pagesWithCursor` |
| Story 6 | `WishlistListIT.emptyForNewUser` |
| Story 7 | `WishlistAvailabilityIT.hiddenProductIsFlagged`, `…inactiveShopIsFlagged`, `…soldOutIsFlagged`, `…purchasableHasNoReason` |
| Story 8 / NFR 9 | `WishlistListIT.showsCurrentPrice` (no wait) |
| Story 9 / NFR 3 | `WishlistCheckIT.savedTrueThenFalse`, `WishlistCheckIT.unknownIdIsFalse` |
| NFR 4 | `WishlistListIT.listsNewestFirstWithFields` asserts the exact field set |
| NFR 6 / Required test: paginated endpoint | `WishlistListIT.sizeAbove100Is400`, `WishlistListIT.tamperedCursorIs400` |
| NFR 7 / Required test: contended write | `WishlistAddRaceIT.parallelSavesLeaveOneRow` |
| NFR 10 / Required test: heavy read endpoint | `WishlistListIT.queryCountIsFixed` (`QueryCounter`) |
| Malformed ID | `WishlistAddIT.malformedIdIs400` |
| NFR 1 / Required test: secured endpoint | `SecuredEndpointsIT` (automatic) |
