# The checkout endpoint sits outside every audience prefix, so the catch-all chain denies it

- **Date/time found:** 2026-12-24 09:58 (+07:00)
- **Status:** resolved
- **Severity:** high
- **Module / feature:** order / order-lifecycle
- **Found by:** ticket-review of `.scratch/order-lifecycle` on `docs/order-lifecycle`
- **Fixed by:** `2a27d55` docs(order): fix the order-lifecycle tickets after ticket review

## What
The spec (Endpoints) and ticket 01 put checkout at `POST /api/v1/checkouts`. `api.md` § URL space puts the caller's own resources under `/api/v1/me/...`, and the security chains follow that: `AudienceSecurityConfiguration` covers only `/api/v1/admin/**`, `/api/v1/seller/**` and `/api/v1/me/**`, and `platform`'s last chain (`SecurityConfiguration.apiFilterChain`) denies every other `/api/v1/**` request. No ticket adds a rule for the path, so every signed-in Buyer would get 403. `SecuredEndpointsIT` would not catch it, because an anonymous request is refused either way.

## Root cause
The path was carried over from backend-rebuild ticket 10's disposition without checking it against `api.md`'s audience prefixes or the deny-by-default chain.

## Fix
Checkout moves to `POST /api/v1/me/checkouts` (user decision, 2026-12-24), so the existing `/api/v1/me/**` chain secures it and no security rule changes. The spec, tickets 01 and 02, and concurrency.md's endpoint list are updated. `CheckoutIT`'s 201 for a signed-in Buyer guards it.

## Lesson
Check every new path against `api.md`'s audience prefixes and the chain that will answer it.
