# ADR-0017: `order` calls `shop` for seller order handling

- Status: Accepted
- Date: 2026-11-29

## Context
Sellers list, view, confirm, ship and cancel their own Shop's Orders. Each Order already stores its `shop_id`, but `order` has to know which Shop the caller owns, so that another Shop's Order returns 404 (`security.md`). `order` depends on `catalog`, which depends on `shop`. Modulith doesn't let a module reach another module's API through a third one.

## Decision
- `order` calls `ShopApi` synchronously to resolve the caller's Shop, then scopes seller order queries and transitions to that Shop's ID.
- New dependency edge: `order → shop`. The graph stays acyclic, because `shop` depends only on `shared` and `media`.

## Rejected alternatives
- **`catalog` re-exports a "caller's shop" lookup:** it leaks `shop`'s responsibility into `catalog`.
- **The caller's Shop ID as a JWT claim:** it changes the token design (ADR-0006), and the claim goes stale when a Shop is created or suspended mid-session.
