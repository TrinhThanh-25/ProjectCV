# 05: Product list

**What to build:** anyone can browse every visible Product as cards, newest first, a cursor page at a time, filter by Category (with sub-categories), price range and Shop, and sort by lowest price. Unknown parameters, sorts and cursors are refused. Then, last, the `inStock` filter. Covers stories 10–15 (P1), then 16 (P2), built and tested after the P1 stories.

**Blocked by:** 03 (the card's `inStock`), 04 (shares `storefront`'s web and query classes)

**Status:** ready-for-agent

Spec: [Storefront browse](../spec.md) (Storefront rules, API contract)

- [x] `GET /api/v1/products` (public) with `category`, `minPrice`, `maxPrice`, `shop`, `sort` (`newest` default, `priceAsc`, `priceDesc`), `cursor`, `size`. Returns `KeysetPage<ProductCardResponse>`, through `KeysetPageRequest`.
- [x] One `JdbcClient` query fragment over `storefront_products` joined to `storefront_shops` (visibility), with the card's `inStock` as an `EXISTS` over `storefront_variants` joined to `storefront_stocks`.
- [x] The cursor codec: Base64URL of the sort, its key and the Product ID. A cursor that doesn't decode or was made for another sort: 400 `VALIDATION_FAILED`. `minPrice > maxPrice`: 400 `VALIDATION_FAILED`.
- [x] The controller compares the request's parameter names with the list's whitelist; any other name is 400 `VALIDATION_FAILED`, answered the way a bad sort is. This list only (Q6); api.md and other lists are unchanged.
- [x] api.md: keyset pagination moves from Planned to a rule.
- [x] Last (P2, story 16): `inStock=true` keeps only cards with a Variant in stock.
- [x] The API filter chain makes the endpoint `permitAll`, security.md's public reads list it, and `SecuredEndpointsIT`'s public list gains it.
- [x] The committed OpenAPI spec is regenerated.

**Contended writes:** none (a read)

| Requirement | Test |
|---|---|
| Story 10 | `ProductListIT.newestFirstInCursorPages` (`nextCursor` null on the last page; hidden Products and those of a deactivated Shop are absent) |
| Story 11 | `ProductListIT.categoryFilterIncludesSubcategories` |
| Story 12 | `ProductListIT.priceRangeOverlaps`, `ProductListIT.reversedPriceRangeIs400` |
| Story 13 | `ProductListIT.sortsByMinPriceAcrossPages` (both directions) |
| Story 14 | `ProductListIT.shopFilterListsOnlyThatShop`, `ProductListIT.unknownShopListsNothing` |
| Story 15 | `ProductListIT.unknownParameterIs400`, `…unknownSortIs400`, `…tamperedCursorIs400` |
| Story 16 | `ProductListIT.inStockFilterDropsSoldOut` |
| Cursor codec | `ProductCursorTest` (round trip, tampered input, cursor of another sort) |
| NFR 4 / Required test: paginated endpoint | `ProductListIT.sizeLimitAndSortWhitelist` |
| Required test: heavy read endpoint (NFR 7) | `ProductListIT.queryCountIsFixed` (`QueryCounter`, same count for 2 and 50 cards) |
| NFR 1 / Required test: secured endpoint | `SecuredEndpointsIT` (public list) |
