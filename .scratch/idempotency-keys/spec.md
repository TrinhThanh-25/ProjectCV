# Idempotency keys

Status: ready-for-agent
Agreed with the user (2026-12-15) over two rounds of grilling (Q1–Q12), every recommendation accepted except Q4's scope question, settled as `(user_id, key)` without the Session. The rules are in [concurrency.md](../../docs/standards/concurrency.md#idempotent-requests) and [api.md](../../docs/standards/api.md#planned), and the auth exclusion in [the ADR on credential endpoints](../../docs/adr/draft-credential-endpoints-never-replay.md).
Roadmap: the [backend rebuild roadmap](../backend-rebuild/spec.md#6-implementation-order-and-feature-folders) built the store inside COD checkout. This spec pulls it forward as its own `platform` feature, so checkout, payment initiation and review creation each opt in with one call.
Blocked by: none.
Rules: [architecture.md](../../docs/standards/architecture.md), [api.md](../../docs/standards/api.md), [persistence.md](../../docs/standards/persistence.md), [transactions.md](../../docs/standards/transactions.md), [concurrency.md](../../docs/standards/concurrency.md), [security.md](../../docs/standards/security.md), [ADR-0013](../../docs/adr/0013-platform-module-for-cross-cutting-infrastructure.md), [ADR-0022](../../docs/adr/0022-edges-from-the-module-table-recheck.md). Terms: [CONTEXT.md](../../CONTEXT.md) (**User**, **Session**). "Idempotency key" is a technical term and stays out of the glossary.

## Problem Statement

A User on a bad connection sends a request, the response never arrives, and the client retries. A User double-taps a button. Either way the server does the work twice. For a create that costs money or is hard to undo (a checkout, a payment, a review), the User ends up with two of them. The client can't tell whether the first request took effect, so it can't retry safely.

## Solution

A client sends an `Idempotency-Key` header, a UUID it makes once per user action and reuses on every retry of that action. The first request with a key does the work and the server remembers its result for 24 hours. A retry with the same key and the same request gets the first result back, with no second effect, even when the two arrive at the same time or the retry comes from a new Session. The same key with a different request is refused with 422, so a client bug can't silently replay the wrong result. A request that fails leaves nothing behind, so the retry runs again.

`platform` offers this as one API that a module's service calls inside its own transaction. No production endpoint uses it yet: checkout, payment initiation and review creation adopt it when they are built. Endpoints that issue credentials never use it ([the ADR](../../docs/adr/draft-credential-endpoints-never-replay.md)).

## User Stories

### Replay

1. As a Buyer, I want a retried request with the same key to return the first result, so that a lost response doesn't create a second checkout.
2. As a Buyer, I want the replay to have the same status and body as the first response, so that my client handles it like the first.
3. As a Buyer, I want two simultaneous requests with the same key (a double tap) to create one result, so that I'm never charged twice.
4. As a Buyer, I want a retry from a new Session to still replay, so that being signed out and back in between the attempts doesn't create a duplicate.
5. As a Buyer, I want a request that failed to leave no trace, so that my retry with the same key runs again and can succeed.

### Refusals

6. As a client developer, I want the same key with a different body refused with 422 `IDEMPOTENCY_KEY_PAYLOAD_MISMATCH`, so that a bug that reuses keys can't replay the wrong result.
7. As a client developer, I want the same key sent to another endpoint refused with 422 `IDEMPOTENCY_KEY_PAYLOAD_MISMATCH`, so that keys never cross between actions.
8. As a client developer, I want a missing `Idempotency-Key` on an endpoint that requires it answered with 400 `VALIDATION_FAILED` naming the header, so that I learn the contract at once.
9. As a client developer, I want a key that is not a UUID answered with 400 `VALIDATION_FAILED` naming the header, so that a malformed key never reaches the store.

### Isolation

10. As a User, I want my keys separate from every other User's, so that another User sending my key neither replays my result nor is refused because of it.

### Expiry

11. As a Buyer, I want a key older than 24 hours to count as new, so that an old key reused much later does fresh work rather than replaying a stale result.
12. As an operator, I want expired keys deleted every hour, so that the table doesn't grow without bound.

### For module developers

13. As a module developer, I want to make an endpoint idempotent with one `platform` call inside my service's transaction, plus one controller parameter, so that every module gets the same behaviour without copying it.
14. As a client developer, I want the OpenAPI spec to show `Idempotency-Key` as a required UUID header on an endpoint that uses it, so that the contract is visible without reading code.

### Priorities and independent tests

All tests run against the test-only endpoint described in Testing Decisions.

| Story | Priority | Independent test |
|---|---|---|
| 1, 2 | P1 | POST twice with one key: both answer 201 with equal bodies, and the endpoint's table holds one row. |
| 3 | P1 | 10 parallel POSTs with one key (`RaceSupport.raceAll`): all answer 201 with equal bodies, and one row exists. |
| 4 | P1 | POST with a key, log the User in again, POST with the new access token and the same key: replayed, one row. |
| 5 | P1 | POST with a body the endpoint rejects (422 domain error), then POST a valid body with the same key: 201 and one row. |
| 6 | P1 | POST, then POST a different body with the same key: 422 `IDEMPOTENCY_KEY_PAYLOAD_MISMATCH`, one row. |
| 7 | P1 | POST to the first test path, then POST the same body and key to the second test path: 422 `IDEMPOTENCY_KEY_PAYLOAD_MISMATCH`. |
| 8, 9 | P1 | POST without the header, then with `not-a-uuid`: both 400 `VALIDATION_FAILED` with an `errors[]` entry for `Idempotency-Key`, and no row. |
| 10 | P1 | User A POSTs with key K, User B POSTs a different body with K: B gets 201 with its own body, two rows. |
| 13 | P1 | Covered by stories 1–10: the test endpoint uses only the public API and the controller parameter. |
| 11 | P2 | POST, advance the test `Clock` past 24 hours, POST a different body with the same key: 201 with the new body. |
| 12 | P2 | Insert keys, advance the `Clock`, run the job: expired rows gone, live ones kept. |
| 14 | P2 | Fetch `/v3/api-docs` in the test context: the test operation lists `Idempotency-Key` as a required header of format `uuid`. |

## Non-Functional Requirements

1. **Security, what is stored:** the stored response holds only what the business tables already hold, never a token, Reset link, Verification code or other secret. An endpoint whose response holds one never uses the store. *(review; the credential-endpoint rule in concurrency.md)*
2. **Security, isolation:** a key is looked up only under the calling User's ID, so no User can read another's stored response. Tested by story 10.
3. **Limits:** a key lives 24 hours. The request body hashed is bounded by the existing 1 MB request limit. Tested by story 11.
4. **Concurrency:** N parallel requests with one key produce exactly one effect and N identical answers. Contended write path: the key insert, raced in story 3's test.
5. **Performance:** a first request costs one extra insert and one update in its own transaction. A replay costs one indexed read and never runs the work. *(review)*
6. **Retention:** expired rows are deleted hourly by a ShedLock-guarded job in one set-based statement. Tested by story 12.
7. **Observability:** a replay and a refusal are logged at DEBUG with the key and the User ID only. The request body and the stored response are never logged. *(review)*

## Implementation Decisions

### Module and interface

- All of it lives in `platform`, which already owns the store by [ADR-0013](../../docs/adr/0013-platform-module-for-cross-cutting-infrastructure.md). The future users (`order`, `payment`, `review`) already have their `→ platform` edges.
- `platform`'s public API gains an `IdempotencyApi` next to `RateLimitApi`. Its one operation takes the User ID, the idempotent request (key and request hash), the response type, and the work to do. It returns the work's result, or the stored result on a replay, or throws `IDEMPOTENCY_KEY_PAYLOAD_MISMATCH`.
- The caller supplies the User ID it already has, because `platform` does not depend on `identity`.
- The operation joins the caller's transaction and fails without one, like `InventoryApi` (concurrency.md#inventory). The key row is therefore written and committed with the business work, or rolled back with it.
- A controller declares a platform-provided parameter type for the idempotent request, resolved by a `platform` argument resolver, the same pattern as paging. The resolver reads the `Idempotency-Key` header, validates it as a UUID, and attaches the request hash. A missing or malformed header throws a platform exception that the Problem Details advice maps to 400 `VALIDATION_FAILED` with an `errors[]` entry for the header, as it does for paging parameters.
- The resolver also documents the header for springdoc as a required `uuid` header on every operation that declares the parameter.

### The algorithm (transactional mode)

1. Insert the row `(user_id, key, request_hash, expires_at)`, ignoring a conflict on `(user_id, key)`. Postgres makes a concurrent insert of the same key wait until the first transaction ends, which serialises double taps without a 409.
2. If the insert wrote a row: run the work, store its result serialised as JSON in `response`, and return it.
3. If the insert hit a row: read it. A row past `expires_at` is replaced as if absent. A row whose `request_hash` differs answers 422 `IDEMPOTENCY_KEY_PAYLOAD_MISMATCH`. Otherwise deserialise `response` into the response type and return it without running the work.
4. A work failure rolls back the whole transaction, key row included, so nothing is stored for a non-2xx outcome.

The controller sets the status, so a replay goes through the same controller code and gets the same status.

### Request hash

- SHA-256 over the HTTP method, the request path and the raw body bytes, as concurrency.md states.
- Raw bytes are needed after Jackson has read the body, so a `platform` filter caches the body only for requests carrying an `Idempotency-Key` header. Every other request is untouched.

### Schema

- A new `platform` migration creates `idempotency_keys`: `user_id` (UUID), `key` (UUID), `request_hash` (fixed-length text), `response` (`jsonb`, null until the work finishes in the same transaction), `expires_at`, `created_at`. Primary key `(user_id, key)`, and an index on `expires_at` for the cleanup job.
- No foreign key to `users`: the table belongs to `platform`, Users are never deleted, and keys expire within a day.
- The row is a short-lived technical record, like a credential row: no `version`, `created_by` or `updated_by` ([the ADR on credential rows](../../docs/adr/draft-credential-rows-are-not-aggregate-roots.md) is the precedent). The ticket that builds it adds the table to that exception or states a sibling exception in persistence.md.
- The standard's `status` column and the lease's `locked_until` are left out: transactional mode never makes an in-progress row visible to another transaction. Lease mode adds them (Out of Scope).

### Cleanup job

- An hourly `@Scheduled` job under ShedLock deletes rows past `expires_at` in one statement, reading the time from the injected `Clock`. Same shape as the hourly Pending image cleanup.

### Documents the building commit updates

- concurrency.md: the store rules move up from Planned with their real tags. The lease rule and the 409 row stay under Planned until lease mode exists.
- api.md: the `Idempotency-Key` header rule moves up from Planned.
- architecture.md: the `platform` row drops "(planned)" for the idempotency store.
- persistence.md: the technical-row exception for `idempotency_keys`.

## Testing Decisions

### What a good test is here

A test checks what a client sees: the status, the Problem Details `code`, the `errors[]` field and the body. It reads the database only for what a client can't see: how many business rows the test endpoint created, and whether a key row exists. It never calls the repository or the store's internals directly, except for the cleanup job's test, which arranges expired rows by SQL.

### Seams

1. **The HTTP API through a test-only endpoint (main seam).** Test sources hold a small controller and service, wired by a nested test configuration that only the idempotency test classes import. Keeping it out of the shared context keeps `OpenApiDriftIT`, `SecuredEndpointsIT` and every other IT unaware of it.
   - The service writes a row to a test-only table and calls `IdempotencyApi` in its own transaction, as checkout will.
   - It exposes two paths (for story 7), and rejects one body value with a domain error (for story 5).
   - `@IntegrationTest` with MockMvc, the shared Postgres container, real JWTs and the test `Clock`. It covers stories 1–11, 13 and 14.
2. **Race test** with `RaceSupport.raceAll` for story 3, in the same context.
3. **The cleanup job,** called directly in an IT after arranging rows (story 12), as `PendingImageCleanupIT` does.
4. **Architecture tests:** `TableOwnershipTest` for `idempotency_keys` under `platform`, and `ModularityTest` for the new API type.

No unit-test seam: the behaviour that matters (waiting on the unique key, rollback removing the row) only exists against real Postgres. When checkout, payment initiation and review creation adopt the API, each adds one test that its endpoint requires the header and replays. The store's own rules are not re-tested there.

### Prior art

- `AuthRateLimitIT` and `RateLimitApi` for a `platform` building block tested through endpoints.
- `PagingArgumentResolverTest` and `AdminUserListIT` for a platform parameter resolver and its 400 `VALIDATION_FAILED` mapping.
- `ShopCreateRaceIT` and `RaceSupport.raceAll` for the race test.
- `PendingImageCleanupIT` and `TestClock` for the hourly job and time travel.
- `RegisterAndLoginIT` for signing a User in twice to get a new Session (story 4).

## Out of Scope

| Item | Owner or reason |
|---|---|
| Using the key on `POST /checkout` | COD checkout step: adopts the API and adds its own replay test. |
| Using the key on review creation | Reviews step. |
| Lease mode (`status`, `locked_until` with a 60 s lease, 409 `IDEMPOTENCY_REQUEST_IN_PROGRESS`) for work that calls an external service outside the transaction | MoMo payment step, the only planned user. Built then, so it's tested against its real caller. |
| Keys on create endpoints whose duplicate is easy to delete (Product, Address, Variant, Option, image slot) | Rejected (grilling Q2): the cost of a duplicate is one delete. |
| Keys on state actions, `PUT` and `DELETE` | Rejected: already idempotent through their guard or HTTP semantics (concurrency.md#duplicate-delivery). |
| Replaying login, Google sign-in, register, refresh or Password reset | Rejected: replay would store secrets in plain form ([the ADR](../../docs/adr/draft-credential-endpoints-never-replay.md)). |
| A key scoped to the Session | Rejected (Q4): a retry from a new Session would create a duplicate. |
| An `Idempotent-Replayed` response header | Rejected (Q9): clients don't need to tell a replay apart. |
| Hashing the body as canonical JSON | Rejected (Q10): a real retry resends the same bytes. |
| An optional header | Rejected (Q3): an optional key is forgotten, and the protection silently goes. |

## Issues

Tickets are in `issues/`, cut so that every P1 story comes before any P2 story. Each ticket carries its Requirements → tests table and its Contended writes line (specs.md#tickets).

| # | Ticket | Blocked by | Stories | Contended writes |
|---|---|---|---|---|
| [01](issues/01-replay-a-keyed-request.md) | Replay a keyed request once per User | none | 1–10, 13 | the key insert (`IdempotencyRaceIT`) |
| [02](issues/02-expire-keys-and-document-the-header.md) | Expire keys and document the header | 01 | 11, 12, 14 | none |

## Further Notes

- The roadmap's COD checkout step loses its "(idempotency store)" part: it now only adopts the API.
- `IDEMPOTENCY_REQUEST_IN_PROGRESS` already exists in `PlatformErrorCode` and stays unused until lease mode. Its `ErrorCodeCatalog` entry needs no change.
- The 1 MB request limit bounds the cached body, so caching it for keyed requests adds no new memory risk.

## Amendment (2026-12-18)

The optional `Idempotency-Key` also applies to the catalog, shop, address, profile, avatar, option, variant, stock, publication and media-slot writes, including state actions, `PUT` and `DELETE` (concurrency.md, Idempotent requests). Their stored response holds only what the business tables already hold, and a media slot replay issues a new presigned URL. Endpoints that return a token (login, register, refresh, Google sign-in, Seller registration) stay out: the credential rule is unchanged. The target tests are the `*IdempotencyTargetIT` classes; they fail until the rule is built. No ticket is cut yet.
