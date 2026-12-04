# Concurrency standards

The database is the source of truth for every business invariant. In-JVM locks never guard one. *(review)*

Rationale: [ADR-0008](../adr/0008-database-enforced-concurrency-control.md), [ADR-0029](../adr/0029-conditional-updates-carry-their-guard.md).

Every hot spot below MUST have a concurrency integration test: N parallel threads against real Postgres, asserting the invariant. See [testing.md](testing.md).

## Conditional updates

- A write that is only allowed while a condition holds carries that condition in its own `WHERE` clause, or locks the row first. This applies whenever a concurrent write can change the condition. *(review)*
- A check on an entity loaded earlier is only a fast path that picks the error response. It never replaces the guard in the write. *(review)*
- The UPDATE's row count decides whether the write happened. *(review)*
- A concurrency test for a threshold (a lockout, a limit, stock) sends more parallel requests than the threshold. It asserts the state after the extra requests too. *(review)*

## Inventory

- Reserve stock with an atomic conditional UPDATE. A row count of 0 means insufficient stock:
  ```sql
  UPDATE stock SET available = available - :q, reserved = reserved + :q
  WHERE variant_id = :v AND available >= :q
  ```
- Multi-variant reservations update rows in ascending variant-ID order, to avoid deadlocks.
- Reservations are rows (`reservation(checkout_id, variant_id, qty, expires_at, status)`), released or committed by ID.
- Invariant under test: stock is never oversold and `available` never goes negative.

## Vouchers

- The usage limit is enforced with a conditional UPDATE on the counter (`used < max`).
- The per-user limit is enforced with a unique constraint on `voucher_redemptions(voucher_id, user_id)`. The violation is mapped to a domain error.

## Order state transitions

- `@Version` optimistic locking on `Order`.
- A state machine inside the entity rejects invalid transitions.
- An optimistic-lock conflict returns **409** with code `CONCURRENT_MODIFICATION`.
- Automatic retry only for internal/system actors, never for user actions.

## Idempotent requests

- The `Idempotency-Key` header is required on `POST /checkout` and on payment initiation.
- Stored in `idempotency_keys(key, user_id, request_hash, status, response, expires_at)`, with a TTL of 24 hours.
- Responses by case:

  | Case | Response |
  |---|---|
  | Same key + same body | Replay the stored response |
  | Same key + different body | 422, code `IDEMPOTENCY_KEY_REUSED` |
  | Same key, still in progress | 409, code `IDEMPOTENCY_REQUEST_IN_PROGRESS` |

## Duplicate delivery

- **MoMo IPN:** a unique constraint on the provider's `transId`. A duplicate insert means it was already processed.
- **State-machine transitions** are idempotent. Example: `PAID` → `PAID` is a no-op.
- **Event listeners** are idempotent too: see [architecture.md](architecture.md#cross-module-communication).

## Scheduled jobs

- Every `@Scheduled` job is guarded by ShedLock (Postgres provider).
- Jobs claim batches with `FOR UPDATE SKIP LOCKED`.

## Threads

- Virtual threads on: `spring.threads.virtual.enabled=true`. *(config)*
- Hot paths avoid `synchronized` and heavy `ThreadLocal` use, because they pin or bloat virtual threads. *(review)*
