# 03: Options, Variants and Stock

**What to build:** the `inventory` module is born. A Seller adds Options with their values to a Product, then creates Variants that each pick one value per Option, with a SKU unique in their Shop, a price in VND, an optional Image of their own and an On-hand quantity. A Product with no Options has exactly one Variant. The Seller edits a Variant's SKU, price and Image, and sets its On-hand quantity. Limits, the Options lock and Stock never going negative all hold under concurrency. Covers stories 13–22 (P1).

**Blocked by:** 02 (Products, `ShopApi`, the Product row lock)

**Status:** ready-for-agent

Spec: [Catalog and stock](../spec.md) (Modules and edges, Option and Variant rules, Schema, API contract)

- [ ] Money persistence: one `@Embeddable` type converting to and from `shared`'s `Money`, as `numeric(19,2)` plus `char(3)`. persistence.md's Money rule moves from Planned into the rules.
- [ ] Create the module `inventory`, depending on `shared` only. `InventoryApi` in `inventory::api`: `create(UUID, int)`, `setOnHand(UUID, int)`, `onHand(Collection<UUID>)` in one query, and `delete(UUID)` (used by ticket 05). Migration in the `inventory` folder: `stocks` as in the spec. `InventoryErrorCode` with `INVENTORY_ON_HAND_BELOW_RESERVED` (409). architecture.md's `inventory` row becomes built, `catalog`'s `package-info` adds `inventory::api`, and concurrency.md's Inventory section moves up as far as the stock columns and the on-hand update.
- [ ] Migration in the `catalog` folder: `product_options`, `product_option_values`, `variants` (with `shop_id`, the price columns and checks, `combination_key`, unique `(shop_id, lower(sku))` and `(product_id, combination_key)`) and `variant_option_values`. All new tables join the ownership map and `TableOwnershipTest`.
- [ ] `CatalogErrorCode` adds `CATALOG_SKU_TAKEN`, `CATALOG_COMBINATION_TAKEN`, `CATALOG_COMBINATION_INVALID`, `CATALOG_OPTIONS_LOCKED` and `CATALOG_LIMIT_EXCEEDED`.
- [ ] `POST /{id}/options` `{ name, values }`: name 1–30, each value 1–50, 1–20 values unique ignoring case (else 400 `VALIDATION_FAILED`), at most 3 Options (else 422 `CATALOG_LIMIT_EXCEEDED`), refused with 409 `CATALOG_OPTIONS_LOCKED` once a Variant exists.
- [ ] `POST /{id}/variants` `{ optionValueIds, sku, price, imageId?, onHand? }`: exactly one value per Option (else 422 `CATALOG_COMBINATION_INVALID`), at most 100 Variants (else 422), `combination_key` from the sorted value IDs, `imageId` checked with `MediaApi.requireUsable` and independent of the Product's Images, and the `stocks` row created through `InventoryApi.create` in the same transaction (`onHand` default 0). Unique violations map by constraint name to `CATALOG_SKU_TAKEN` or `CATALOG_COMBINATION_TAKEN`.
- [ ] `PUT /{id}/variants/{variantId}` `{ sku, price, imageId?, onHand }`: full replace, the combination unchanged, `onHand` required (0 to 1,000,000). The On-hand quantity is set through `InventoryApi.setOnHand`, one conditional UPDATE whose row count decides the 409, in the same transaction as the Variant row, so a 409 changes nothing. Returns the Variant. No separate stock endpoint (api.md, one level of nesting).
- [ ] Every Option, Variant and stock write locks the Product row first, scoped to the caller's Shop. An Option or Variant ID that isn't the Product's is 404 `CATALOG_PRODUCT_NOT_FOUND`.
- [ ] The detail and list now show `options`, `variants` (`{ id, optionValueIds, sku, price, image, onHand }`) and `variantCount`, with `onHand` read through one `InventoryApi.onHand` call per response. Prices, SKUs and quantities are not logged.
- [ ] The committed OpenAPI spec is regenerated.

**Contended writes:** SKU uniqueness per Shop, the 100-Variant cap and combination uniqueness, the Options lock (Option create vs Variant create), setting on-hand against `reserved`

| Requirement | Test |
|---|---|
| Story 13 | `ProductOptionIT.createsOptionWithValues`, `ProductOptionIT.duplicateValueIgnoringCaseIs400` |
| Story 14 | `ProductVariantIT.createsVariantWithStock` (detail `onHand`, `stocks` row, default 0, own Image), `ProductVariantIT.unusableVariantImageIs422` |
| Story 15 | `ProductVariantIT.productWithoutOptionsHasOneVariant` |
| Story 16 | `ProductVariantIT.invalidCombinationIs422`, `ProductVariantIT.repeatedCombinationIs409` |
| Story 17 | `ProductVariantIT.skuTakenInShopIgnoringCase`, `ProductVariantIT.sameSkuInAnotherShopIsAllowed` |
| Story 18 | `ProductOptionIT.addingOptionAfterVariantIsLocked` |
| Story 19 | `ProductOptionIT.limitsOnOptionsAndValues`, `ProductVariantIT.hundredAndFirstVariantIs422` |
| Story 20 | `ProductVariantIT.putReplacesSkuPriceAndImage` |
| Story 21 | `VariantStockIT.setsOnHand` |
| Story 22 | `VariantStockIT.negativeOnHandIs400`, `VariantStockIT.onHandBelowReservedIs409` (`reserved` arranged by SQL) |
| NFR: limits at each boundary (Variant) | `ProductVariantIT.invalidInputIsRejectedAtEachBoundary` (SKU blank and 65, price 0 → 400 `VALIDATION_FAILED`, price with a fraction → 400 `MALFORMED_REQUEST`, On-hand 1,000,001 → 400; on `POST` and `PUT`) |
| NFR: limits at each boundary (Option) | `ProductOptionIT.invalidInputIsRejectedAtEachBoundary` (name blank and 31, value blank and 51, 0 and 21 values → 400 `VALIDATION_FAILED`) |
| Story 10 (Options and Variants) / Required test: ownership rule | `ProductVariantIT.otherShopsVariantIs404`, `ProductOptionIT.otherShopsOptionIs404` |
| NFR: SKU under concurrency | `VariantSkuRaceIT` |
| NFR: Variant cap and combination under concurrency | `VariantLimitRaceIT` |
| NFR: Options lock under concurrency | `OptionsLockRaceIT` |
| NFR: on-hand set under concurrency | `StockSetRaceIT` |
| NFR: constant queries on detail with Variants | `SellerProductIT.detailRunsConstantQueries` (extended with Options and Variants) |
| Required test: contended write path | `VariantSkuRaceIT`, `VariantLimitRaceIT`, `OptionsLockRaceIT`, `StockSetRaceIT` |
| Required test: secured endpoint, 401 | `SecuredEndpointsIT` |
| Architecture: new module, edge and tables | `ModularityTest`, `TableOwnershipTest` |
