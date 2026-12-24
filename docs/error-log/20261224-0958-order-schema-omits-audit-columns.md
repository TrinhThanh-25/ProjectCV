# The order-lifecycle schema omits the audit columns persistence.md requires

- **Date/time found:** 2026-12-24 09:58 (+07:00)
- **Status:** resolved
- **Severity:** medium
- **Module / feature:** order / order-lifecycle
- **Found by:** ticket-review of `.scratch/order-lifecycle` on `docs/order-lifecycle`
- **Fixed by:** `2a27d55` docs(order): fix the order-lifecycle tickets after ticket review

## What
`persistence.md` § Tables and columns requires every aggregate root to carry `created_at`, `updated_at`, `created_by`, `updated_by` and `version`, and every child row `created_at` and `updated_at`. The spec's Schema lists the columns of `checkouts`, `orders`, `order_items`, `payments`, `payment_lines` and `reservations` without them (`checkouts` has only `id, buyer_id, placed_at, version`). Ticket 01 says to build the tables "as the spec's Schema lists them".

## Root cause
The schema was written as a list of business columns, and the standard's mandatory columns were left implicit.

## Fix
The spec's Schema now states the audit columns for the aggregate roots (Checkout, Order, Payment) and the child rows (Order items, Payment lines, Reservations), and ticket 01 builds them. `payment_lines` loses its `version`: it is a child row changed only by guarded UPDATEs.

## Lesson
A spec that lists columns lists all of them, the standard ones included.
