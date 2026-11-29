# ADR-0007: Checkout's critical section runs as one local transaction

- Status: Accepted
- Date: 2026-11-29

## Context
Checkout touches cart, inventory, promotion, order and payment. All modules share one Postgres database in one process.

## Decision
- One local transaction covers: validating the cart, reserving stock, redeeming the voucher, and creating the checkout and its orders.
- After-commit work runs through events.
- Unpaid MoMo checkouts are expired by a scheduled job that releases reservations and voucher usage.
- No network I/O inside a transaction.
- Rules: [transactions.md](../standards/transactions.md).

## Rejected alternatives
- **A saga with compensation events:** far more complex, with no benefit inside one process and one database.
