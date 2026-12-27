# OrderAwaitingConfirmationEvent is not named in the past tense

- **Date/time found:** 2026-12-24 09:58 (+07:00)
- **Status:** resolved
- **Severity:** low
- **Module / feature:** order / order-lifecycle
- **Found by:** ticket-review of `.scratch/order-lifecycle` on `docs/order-lifecycle`
- **Fixed by:** `2a27d55` docs(order): fix the order-lifecycle tickets after ticket review

## What
`architecture.md` (events rule, line 89, and the naming table) requires an event name in the past tense with the `Event` suffix (`OrderPlacedEvent`). The spec (Events) and ticket 09 name `OrderAwaitingConfirmationEvent`, which names a state, not something that happened.

## Root cause
The name followed the status it marks (`AWAITING_CONFIRMATION`) instead of the naming rule.

## Fix
Renamed `OrderPlacedEvent` in the spec and ticket 09, defined as the Order reaching its Seller: at checkout for COD, after payment for MoMo.

## Lesson
Name an event for the thing that happened, even when it marks entry into a state.
