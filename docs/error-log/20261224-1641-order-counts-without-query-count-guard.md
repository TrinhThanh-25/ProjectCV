# The Buyer's Order counts endpoint had no N+1 guard

- **Date/time found:** 2026-12-24 16:41 (+07:00)
- **Status:** resolved
- **Severity:** low
- **Module / feature:** order / buyer order history
- **Found by:** code-review Standards axis on `docs/order-lifecycle` (ticket 03, uncommitted)
- **Fixed by:** `d1325d0` feat(order): list, count and show the Buyer's Orders

## What
`GET /api/v1/me/orders/counts` returns a list, which makes it a heavy read endpoint under testing.md#required-tests, but no test asserted its query count. The ticket's requirements → tests table listed guards only for the list and the detail.

## Root cause
The endpoint is one grouped query by construction, so the guard looked unnecessary and the ticket table left it out.

## Fix
Added `BuyerOrderListIT.countsQueryCountIsFixed`, which compares a Buyer with no Orders against one with Orders in three statuses, and named it in the ticket's NFR 11 row.

## Lesson
A list-returning endpoint gets its `QueryCounter` guard even when its query count looks fixed by construction.
