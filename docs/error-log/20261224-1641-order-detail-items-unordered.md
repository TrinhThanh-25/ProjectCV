# The Order detail listed its items in no fixed order

- **Date/time found:** 2026-12-24 16:41 (+07:00)
- **Status:** resolved
- **Severity:** low
- **Module / feature:** order / buyer order history
- **Found by:** code-review Spec axis on `docs/order-lifecycle` (ticket 03, uncommitted)
- **Fixed by:** `d1325d0` feat(order): list, count and show the Buyer's Orders

## What
`Order.items` was a `@OneToMany` list with no `@OrderBy`, loaded by `OrderRepository.findByIdAndBuyerId` through an entity graph. The list query sorts items by ID, but the detail could return them in any order. Story 16 asks for an Order that "stays as it was", and `BuyerOrderDetailIT` compares whole bodies, which would turn flaky with more than one item.

## Root cause
The collection was mapped for checkout, which only writes it. No read path needed an order until this ticket.

## Fix
Added `@OrderBy("id")` to `Order.items`, so every read lists items in the same order as the list endpoint.

## Lesson
A mapped collection that a response shows needs an explicit order.
