# ADR-0016: `catalog` calls `inventory` for seller stock

- Status: Accepted
- Date: 2026-11-29

## Context
Sellers set the on-hand stock of their own Variants. `inventory` depends only on `shared`, so it can't check that the caller's Shop owns a Variant. Ownership is known in `catalog`, where every product belongs to a shop.

## Decision
- Seller stock is set through `catalog`'s seller variant endpoints. `catalog` checks ownership, then calls `InventoryApi` synchronously to create the stock row or set the on-hand quantity.
- New dependency edge: `catalog → inventory`.
- `inventory` keeps no shop ownership data and serves no endpoint. Reservations stay internal.

## Rejected alternatives
- **`inventory` listens to "variant created" events and serves its own seller endpoint** (edge `inventory → catalog`): `inventory` would have to copy shop ownership, and the new Variant would have no stock row until the event is processed.
