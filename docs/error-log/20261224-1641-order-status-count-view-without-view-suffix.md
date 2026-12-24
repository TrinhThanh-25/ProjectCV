# The Order status count record a service returns lacked the `View` suffix

- **Date/time found:** 2026-12-24 16:41 (+07:00)
- **Status:** resolved
- **Severity:** low
- **Module / feature:** order / buyer order history
- **Found by:** code-review Standards axis on `docs/order-lifecycle` (ticket 03, uncommitted)
- **Fixed by:** `d1325d0` feat(order): list, count and show the Buyer's Orders

## What
`BuyerOrderQueryService.counts` returned `List<StatusCount>`. architecture.md's naming table says a record a service returns to its callers takes the `*View` suffix, and "a class takes the suffix of its role".

## Root cause
The rule was missed: the record was named for its content, while its siblings `OrderSummaryView` and `OrderDetailView` in the same change followed the rule.

## Fix
Renamed it to `StatusCountView`. The naming rule has no automatic check (review).

## Lesson
Check every new record in `service` against architecture.md's naming table before the first build.
