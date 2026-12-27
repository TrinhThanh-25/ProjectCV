# ADR-0033: `media` depends on `platform` for the slot rate limit

- Status: Accepted
- Amended by: draft ADR "Identity owns accounts and the access token" (media also depends on `identity`)
- Date: 2026-12-01
- Amended by: [ADR-0037](0037-module-edges-declared-in-code.md) (edges are declared in code)

## Context
Media upload story 14 limits upload-slot requests to 30 per User per hour (security.md#abuse-protection), and issue 08 says to reuse the existing `platform` rate-limit plumbing. `RateLimitApi` is owned by `platform` (ADR-0013, ADR-0025). The module table said `media` depends only on `shared`, so this is a new edge.

## Decision
- Add the edge `media → platform`, for `RateLimitApi` only. The graph stays acyclic: `platform` depends only on `shared`.
- The limit is the named entry `image-slot-user` under `marketplace.rate-limit.limits`, keyed by the User ID. There is no per-IP limit.

## Rejected alternatives
- **A second Bucket4j setup inside `media`:** two places for the limits, the 429 body and `Retry-After`.
- **A filter in `platform` that knows the slot path:** `platform` would know a module's endpoints (rejected the same way in ADR-0025).

## Consequences
- `media` may call only `RateLimitApi` from `platform`.
- The PENDING cap (20 per User) is a soft cap by decision (media-upload spec): the count takes no lock, and the rate limit bounds any overshoot. A request the cap refuses still uses a rate-limit token.
