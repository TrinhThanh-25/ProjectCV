# Voucher apply, remove and deactivate refuse the optional Idempotency-Key that concurrency.md requires

- **Date/time found:** 2026-12-24 20:52 (+07:00)
- **Status:** resolved
- **Severity:** high
- **Module / feature:** promotion, cart / vouchers
- **Found by:** ticket-review of `.scratch/vouchers` on `feat/vouchers`
- **Fixed by:** `6de9d91` docs(promotion): fix the vouchers spec and tickets after ticket review

## What
concurrency.md § Duplicate delivery: a state action (deactivate is named), a `PUT` and a `DELETE` "still accept an **optional** `Idempotency-Key`". Every existing Cart write carries `@Idempotent` (`CartController`). The vouchers spec NFR 9 says Claim, apply, remove and deactivate "are idempotent by design and take no key". Ticket 01's Documents section also omits concurrency.md § Idempotent requests, whose list of endpoints taking the optional key must name the voucher endpoints.

## Root cause
Grilling Q10 reasoned from HTTP semantics alone ("idempotent by design, need no key") and missed the rule that such endpoints still take the optional key.

## Fix
The user chose to narrow the standard rather than the spec (2026-12-24): only voucher create takes the optional key, and naturally idempotent edit, deactivate, apply, remove and Claim take none. Ticket 01 changes concurrency.md § Duplicate delivery to say new naturally idempotent endpoints take no key, keeping the existing optional-key endpoints, and adds voucher create to § Idempotent requests. The spec NFR 9 records the reason. Guarded by `VoucherIdempotencyIT` and the plain repeat tests (`AdminVoucherIT.repeatedEditIsSame`, stories 9, 18, 24, 25).

## Lesson
"Idempotent by design" does not exempt an endpoint from the optional key; check concurrency.md § Duplicate delivery.
