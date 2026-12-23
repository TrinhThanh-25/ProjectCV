# The storefront-browse spec moves Product create to the writer idempotency path without the `catalog → platform` edge

- **Date/time found:** 2026-12-23 14:24 (+07:00)
- **Status:** resolved
- **Severity:** medium
- **Module / feature:** catalog / storefront-browse
- **Found by:** ticket-review of `.scratch/storefront-browse`, confirmed against architecture.md's `catalog` and `shop` rows
- **Fixed by:** `4923203` docs: plan storefront-browse with its spec, tickets and ADRs

## What
`.scratch/storefront-browse/spec.md` (Product Slug) and ticket 01 move `POST /api/v1/seller/products` off `@Idempotent` so the Slug retry can catch a unique violation, and have its writer call `IdempotencyApi.execute`. `IdempotencyApi` is in `platform::api`. architecture.md's `catalog` row allows only `shared`, `media::api`, `identity::api`, `identity::id`, `shop::api`, `shop::id` and `inventory::api`, and `ModularityTest` enforces it. When `shop` needed the same call, it took an ADR (`draft-shop-depends-on-platform-for-idempotency.md`). Neither the spec nor the ticket declares the edge, amends the row, or names an ADR.

## Root cause
The path move followed concurrency.md#idempotent-requests, but its consequence on the module graph was not traced.

## Fix
Not fixed yet. Options: declare `catalog → platform::api` with an ADR and the architecture.md row, as `shop` did; or make the Slug collision-free without a catch, so Product create stays on `@Idempotent`.

## Lesson
When a spec moves an endpoint between idempotency paths, check the module's allowed edges for `platform::api`.

## Update 2026-12-23
The user chose the edge. `docs/adr/draft-catalog-depends-on-platform-for-idempotency.md` records it; the spec and ticket 01 declare it, amend architecture.md's `catalog` row, and check it with `ModularityTest`.
