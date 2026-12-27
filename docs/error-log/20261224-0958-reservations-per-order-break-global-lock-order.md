# Reserving per Order cannot lock stock rows in ascending Variant order across the Checkout

- **Date/time found:** 2026-12-24 09:58 (+07:00)
- **Status:** resolved
- **Severity:** high
- **Module / feature:** order / order-lifecycle
- **Found by:** ticket-review of `.scratch/order-lifecycle` on `docs/order-lifecycle`
- **Fixed by:** `2a27d55` docs(order): fix the order-lifecycle tickets after ticket review

## What
`concurrency.md` (Planned, Inventory) requires a multi-variant reservation to update rows in ascending Variant ID order, to avoid deadlocks. The spec (Checkout flow step 6) calls `InventoryApi.reserve(orderId, lines)` once per Order and also promises ascending Variant ID across the whole Checkout. Ticket 01 says the same. Per-Order calls sort only within each Order, so two checkouts holding Variants of the same two Shops can lock them in opposite orders and deadlock. `CheckoutStockRaceIT` races one Variant only, so it would not show this.

## Root cause
The per-Order Reservation key (round 2 Q5) changed the call shape, but the lock-order rule was copied without checking that one call per Order can still meet it.

## Fix
`InventoryApi.reserve(lines)` takes every Order's lines in one call per Checkout and sorts them all by Variant ID (user decision, 2026-12-24). The spec, ticket 01 and the draft Reservation ADR are updated. `CheckoutStockRaceIT.opposingCartOrdersDontDeadlock` guards it.

## Lesson
When the unit of a call changes, re-check the lock-order rule against the new call boundary.
