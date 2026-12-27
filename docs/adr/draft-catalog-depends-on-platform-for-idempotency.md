# ADR (draft): `catalog` depends on `platform` for idempotency

- Status: Accepted
- Date: 2026-12-23
- Decided in: [storefront-browse](../../.scratch/storefront-browse/spec.md) ticket review, finding F-01 (user choice: add the edge).

## Context
Product create gains a Slug, unique across the platform, and retries once on a slug conflict, as Shop create does. That retry catches a unique violation, so Product create can no longer run under the `@Idempotent` filter's one transaction ([the two-paths ADR](draft-two-idempotency-paths-split-by-slow-work.md)). It takes the key in its writer through `IdempotencyApi.execute` and `IdempotentRequest`, both owned by `platform`. The module table gave `catalog` no edge to `platform`.

## Decision
- Add the edge `catalog → platform::api`, for `IdempotencyApi` and `IdempotentRequest` only, as [`shop`](draft-shop-depends-on-platform-for-idempotency.md) did. The graph stays acyclic: `platform` depends only on `shared`.

## Rejected alternatives
- **A collision-free Slug with no retry** (for example a suffix from the Product ID), so create stays on `@Idempotent`: the user chose the Shop rule's readable `name-2` suffixes (grilling Q3).
- **A savepoint under the filter:** hides the aborted-transaction rule instead of following transactions.md.

## Consequences
- `catalog` may use only `platform::api`'s idempotency types.
