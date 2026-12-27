# ADR (draft): `shop` depends on `platform` for idempotency

- Status: Accepted
- Date: 2026-12-22

## Context
A keyed Shop create catches a unique violation and then queries or retries, so it cannot run under the `@Idempotent` filter's one transaction ([the two-paths ADR](draft-two-idempotency-paths-split-by-slow-work.md)). It takes the key in `ShopWriter` through `IdempotencyApi.execute` and the `IdempotentRequest` parameter, both owned by `platform`. The module table gave `shop` no edge to `platform`, so this is a new edge, as `media` needed for rate limits ([ADR-0033](0033-media-depends-on-platform-for-rate-limits.md)).

## Decision
- Add the edge `shop → platform::api`, for `IdempotencyApi` and `IdempotentRequest` only. The graph stays acyclic: `platform` depends only on `shared`.

## Rejected alternatives
- **Keep Shop create on `@Idempotent` with a savepoint:** hides the aborted-transaction rule instead of following transactions.md.
- **A second idempotency store inside `shop`:** two places for the key rules and the 24-hour TTL.

## Consequences
- `shop` may use only `platform::api`'s idempotency types.
