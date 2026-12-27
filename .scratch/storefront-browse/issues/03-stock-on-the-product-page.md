# 03: Stock on the Product page

**What to build:** `inventory` publishes a snapshot of each Variant's available quantity, `storefront` keeps it, and the Product page shows `available` and `inStock` per Variant. A sold-out Product stays visible. Covers story 7 (P1).

**Blocked by:** 02 (the Product page and the `storefront` module)

**Status:** ready-for-agent

Spec: [Storefront browse](../spec.md) (Events, Storefront rules)

- [ ] A new `inventory` migration: `stocks.version bigint NOT NULL DEFAULT 0`. Every statement in `StockRepository` sets `version = version + 1`.
- [ ] `inventory::event`: `StockChangedEvent(variantId, version, available)`, published by `InventoryService` on create and set On-hand, after the statement. Delete publishes none.
- [ ] `storefront`: migration for `storefront_stocks`, and a listener applying the guarded upsert.
- [ ] `ProductPageResponse` Variants gain `available` and `inStock`, joined from `storefront_stocks` through `storefront_variants`. A Variant with no stock row is `available: 0, inStock: false`.
- [ ] architecture.md: the `inventory` row's event moves from planned to built. persistence.md: the ownership map gains `storefront_stocks`.
- [ ] The committed OpenAPI spec is regenerated.

**Contended writes:** applying a stock snapshot (two On-hand edits of one Variant delivered at once)

| Requirement | Test |
|---|---|
| Story 7 | `ProductPageStockIT.variantShowsAvailableAndInStock` (0 → false, 5 → true; the Product stays visible) |
| Stock event before its Product snapshot | `StockProjectionOrderingIT.stockArrivingFirstIsKept` |
| NFR 6: newest snapshot wins | `StockProjectionOrderingIT.olderSnapshotIsIgnored` |
| Required test: event listener (duplicate) | `StockProjectionOrderingIT.sameSnapshotTwiceChangesNothing` |
| Required test: contended write path | `StockProjectionRaceIT` (many versions raced: the highest stays) |
| Stock version bumps on every statement | `VariantStockConsistencyIT` (extended) |
| Required test: heavy read endpoint (NFR 7) | `ProductPageIT.queryCountIsFixed` (still fixed with stock) |
