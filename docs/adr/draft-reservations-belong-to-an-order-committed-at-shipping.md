# ADR-draft: A Reservation belongs to one Order and is committed at Shipping

- Status: Proposed
- Date: 2026-12-24

## Context
Checkout reserves stock so that two Buyers can't buy the same last unit (ADR-0007, `concurrency.md`). The planned schema keyed Reservations by Checkout and gave each an expiry time. Legacy committed the stock (took it out of the On-hand quantity) only when the Buyer confirmed receipt, and never released it at all.

The order lifecycle has since been settled ([order-lifecycle spec](../../.scratch/order-lifecycle/spec.md)):
- each Order of a Checkout is cancelled on its own (ADR-0003);
- an Order can't be cancelled once it ships;
- only an unpaid MoMo Checkout expires, and its 15-minute deadline belongs to the Payment;
- a shipped Order may stay open for up to 7 days before Auto-completion.

## Decision
- Reservations are rows `reservations(order_id, variant_id, quantity, status)` in `inventory`, one set per Order, with status `ACTIVE`, `RELEASED` or `COMMITTED`.
- `InventoryApi.reserve(lines)` creates them at checkout, in one call with every Order's lines, locking the stock rows in ascending Variant ID across the whole Checkout. `release(orderId)` returns the quantity to available when the Order is cancelled or its Checkout expires. `commit(orderId)` takes it out of `reserved` for good when the Order **ships**, which lowers the On-hand quantity.
- A Reservation carries no expiry time. The expiry job finds overdue Payments and releases their Orders' Reservations.
- Rows are kept after release or commit.

## Rejected alternatives
- **Keyed by Checkout:** cancelling one Order would have to release only some rows of a Checkout's set, which means tracking which rows belong to which Order anyway.
- **Commit at completion (legacy):** for up to 7 days the Seller's On-hand would count goods already on a truck, and the "before Shipping, release; after Shipping, committed" line that matches the cancel rule would be lost.
- **An expiry time on each Reservation:** a second clock for the same deadline as the Payment's, and a COD Order has no deadline at all.
