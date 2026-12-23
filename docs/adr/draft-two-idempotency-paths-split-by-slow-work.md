# ADR (draft): Two idempotency paths, chosen by whether the request does slow work

- Status: Accepted
- Date: 2026-12-20
- Amends: concurrency.md#idempotent-requests (no earlier ADR).

## Context
An endpoint takes an `Idempotency-Key` in one of two ways. The `@Idempotent` marker makes the `platform` filter run the whole request (controller, service, writer) in one transaction, claim the key, and store the HTTP response. Email verification, Password reset and the media upload slot instead call `IdempotencyApi.execute` from the service, inside the writer's own transaction, because they need things the filter cannot give: a key scoped by the operation for anonymous calls, a request compared by its normalised email, and a fresh presigned URL on replay.

The architecture review of 2026-12-19 found the cost of the filter's shape. `POST /me/email-change` is `@Idempotent`, and `EmailChangeService.start` checks the current password with BCrypt before calling its writer. With a key, the BCrypt check runs inside the filter's transaction, and the writer's User-row lock is held until the filter commits. That breaks transactions.md (no slow work inside a transaction) and undoes the split between the orchestrating service and its writer. The overengineering audit had first called the second path duplication.

## Decision
- Keep both paths, and decide by whether the request does slow work.
- `@Idempotent` is only for an endpoint whose whole request is short database work. Today: Product edit, publish and the other Product endpoints, Profile and Address. Shop create and Product create take the key in their writer, because they retry on a slug conflict.
- An endpoint with slow work before its writer (a password hash check, an external call) calls `IdempotencyApi.execute` from its writer, inside the writer's transaction. Email change moves to this path.
- Both paths share the store, its key claim, replay table and TTL. Only where the transaction opens differs.

## Rejected alternatives
- **One service-level path for every endpoint, with the filter only reading the key:** the transaction would always wrap only the writer, but replay would have to serialise each service's result instead of the stored HTTP body, and all five filter endpoints would be rewritten to fix one.
- **Keep the filter for every endpoint and accept the held lock:** the User row would stay locked through a BCrypt check on every keyed Email change start, which queues sign-in and every other account write behind it.

## Consequences
- concurrency.md states which path an endpoint takes.
- Adding slow work to an `@Idempotent` endpoint's request path means moving it to the service path in the same change.
- The mechanism is tested once (`IdempotencyIT`, `IdempotencyRaceIT`). Each endpoint keeps one replay test, plus a test for anything of its own (the fresh presigned URL, the anonymous scope, a stored wrong code).
