# The storefront-browse spec adds public endpoints without updating security.md's public list

- **Date/time found:** 2026-12-23 14:24 (+07:00)
- **Status:** resolved
- **Severity:** low
- **Module / feature:** storefront / storefront-browse
- **Found by:** ticket-review of `.scratch/storefront-browse`, confirmed by a second read of security.md
- **Fixed by:** `4923203` docs: plan storefront-browse with its spec, tickets and ADRs

## What
security.md (line 61) lists the `permitAll` paths: "`/api/v1/auth/**` and public reads (`GET /api/v1/categories`)". The spec adds three public `GET`s (`/api/v1/products`, `/api/v1/products/{slug}`, `/api/v1/shops/{slug}`). Its "Documents changed" list and tickets 02, 04 and 05 name only `SecuredEndpointsIT`'s list, not security.md or the `apiFilterChain` configuration that `SecuredEndpointsIT` says makes them public.

## Root cause
The documents-changed list was built from architecture.md, api.md and persistence.md, and security.md was not read.

## Fix
Not fixed yet. Add security.md's public-read line, and the `apiFilterChain` change, to tickets 02, 04 and 05.

## Lesson
A new `permitAll` endpoint touches security.md, the filter chain and `SecuredEndpointsIT` together.

## Update 2026-12-23
Tickets 02, 04 and 05 now change the API filter chain, security.md's public reads and `SecuredEndpointsIT` together; the spec's documents-changed list names security.md.
