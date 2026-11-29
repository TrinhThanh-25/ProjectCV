# ADR-0014: An event-fed `storefront` read model for buyer browsing

- Status: Accepted
- Date: 2026-11-29

## Context
Product cards, product detail and shop pages show values owned by other modules: sold count (`order`), ratings (`review`), follower count (`engagement`), active product count (`catalog`), and stock availability (`inventory`). The product list must filter and sort by them, so they must sit in one table.

`catalog` and `shop` cannot listen to those modules' events. Spring Modulith counts an event listener as a dependency, and `order`, `review` and `engagement` already depend on `catalog` or `shop`, so it would create a cycle. Pushing the values with synchronous calls along existing edges would break ADR-0002, which sends side effects through events.

## Decision
- Add a `storefront` module that communicates by events only. It listens to events from `catalog`, `shop`, `order`, `review`, `engagement` and `inventory`, and keeps projections in schema `storefront`. No module depends on it.
- It serves the buyer browse reads: the product list (filters and sorts), product detail, and the shop page, each with its statistics.
- `catalog` and `shop` keep their seller and admin endpoints and their `*Api`. Product reviews and review statistics stay in `review`.
- `inventory` publishes an availability-changed event per Variant. `storefront` keeps an in-stock flag and an available count, which are eventually consistent. Checkout still reserves stock synchronously, so a stale count cannot oversell.
- Projection listeners are idempotent, like every listener.

## Rejected alternatives
- **Synchronous pushes into `catalog` and `shop`:** contradicts ADR-0002 and couples every write to the stat owner's transaction.
- **Owners serve their own stats and the client composes them:** the product list could no longer sort or filter by rating or sold count.
