# ADR (draft): Events that feed a projection are versioned snapshots

- Status: Accepted
- Date: 2026-12-23
- Amends: [ADR-0014](0014-storefront-read-model.md) (its "availability-changed event per Variant" is `StockChangedEvent`).
- Decided in: [storefront-browse](../../.scratch/storefront-browse/spec.md) grilling, Q9–Q11.

## Context
ADR-0014 makes `storefront` an events-only read model of Products, Shops and Stock. `catalog`, `shop` and `inventory` published no events before it. Events are delivered at least once, asynchronously and in no guaranteed order (architecture.md#cross-module-communication), so a late event must not overwrite a newer one, and a duplicate must change nothing. A merged event record can only gain fields (architecture.md), so its shape is hard to change later.

## Decision
- An event that feeds a projection is a **snapshot**: after every write to its row, the owner publishes one event carrying every value the projection shows, whatever changed (`ProductChangedEvent`, `ShopChangedEvent`, `StockChangedEvent`). It is published for every status, so hiding or archiving travels the same path as publishing.
- Each snapshot carries the row's **version**, a number that strictly increases with every write: the Product's and the Shop's JPA `version`, and a new `stocks.version`. Writes to a Product's Options, Variants and Images take the Product row lock with a forced increment, so they bump the Product's version too.
- The listener applies a snapshot only if its version is newer than the stored one, in one conditional statement (ADR-0029). An older or repeated snapshot is ignored. That makes the listener idempotent and order-independent with no other logic.

## Rejected alternatives
- **One event per action** (`ProductPublished`, `VariantPriceChanged`…): many event types to keep compatible, and each listener needs its own ordering rule.
- **A change time per field, as `notification`'s Recipient does:** depends on the clock, and two writes in one millisecond tie. The row lock already gives a strict order for free.

## Consequences
- Snapshots are larger than per-action events. A Product snapshot carries its Variants and Images, bounded by the catalog limits.
- A new value shown by `storefront` is a new field on the snapshot, so the record grows only by addition.
- Reservations in `order-lifecycle` publish the same `StockChangedEvent`, with no new design.
