# Ticket 09's required event-listener test has no measurable outcome

- **Date/time found:** 2026-12-24 09:58 (+07:00)
- **Status:** resolved
- **Severity:** medium
- **Module / feature:** order / order-lifecycle
- **Found by:** ticket-review of `.scratch/order-lifecycle` on `docs/order-lifecycle`
- **Fixed by:** `2a27d55` docs(order): fix the order-lifecycle tickets after ticket review

## What
`testing.md` § Required tests requires an event listener to have a test that delivering the same event twice leaves the same state. Ticket 09 says a repeated delivery "behaves like the other `notification` listeners" and names `OrderEmailIT.repeatedEventBehavesLikeOtherListeners`, without saying what it asserts. The other listeners differ: the recipient-directory listeners keep one entry, while `AuthEmailService` accepts sending again (ADR-0026).

## Root cause
The ticket pointed at existing behaviour instead of stating it.

## Fix
Ticket 09 and the spec now say a redelivered event sends the email again (at least once, ADR-0026) and stores nothing, checked by `OrderEmailIT.redeliverySendsAgainAndStoresNothing`.

## Lesson
An acceptance criterion names the outcome, never "like the others".
