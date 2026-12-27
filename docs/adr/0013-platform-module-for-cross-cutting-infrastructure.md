# ADR-0013: A `platform` module for cross-cutting infrastructure

- Status: Accepted
- Amended by: draft ADR "Identity owns accounts and the access token" (`CurrentUser` and JWT ownership)
- Date: 2026-11-29

## Context
Several pieces required by the standards belong to no business module: the security filter chain, the `CurrentUser` implementation, Bucket4j rate limiting ([security.md](../standards/security.md#abuse-protection)), the `idempotency_key` store ([concurrency.md](../standards/concurrency.md#idempotent-requests)), global Problem Details handling, CORS, and the ShedLock and Modulith event publication tables. `shared` cannot hold them, because it holds no business logic and no schema.

## Decision
- Add a `platform` module. It depends only on `shared` and owns schema `platform`.
- It owns:
  - the main `SecurityFilterChain`, JWT verification, and the `CurrentUser` implementation
  - the Bucket4j rate-limit filter, with values read from config
  - the idempotency store and its handling of the `Idempotency-Key` header
  - the global Problem Details `@RestControllerAdvice`
  - CORS configuration
  - the ShedLock lock table and the Modulith event publication table
- New dependency edges: `order → platform` and `payment → platform`, both for idempotency.
- Google login issues our own tokens, so `user` contributes its own filter chain for `/api/v1/auth/**`. `platform` gains no dependency on `user`.
- Scheduled jobs stay in their own modules. They only use the lock table.

## Rejected alternatives
- **Separate `ratelimit` and `idempotency` modules, with the filter chain in `user`:** more modules and ADRs for the same concerns, and `user` would carry URL rules for every other module.
- **An idempotency table per consumer, with helpers in `shared`:** duplicated tables, and `shared` would have to allow non-business logic.
