# Concurrency standards

The database is the source of truth for every business invariant. In-JVM locks never guard one. *(review)*

Rationale: [ADR-0008](../adr/0008-database-enforced-concurrency-control.md), [ADR-0029](../adr/0029-conditional-updates-carry-their-guard.md).

Every contended write path has a race test against real Postgres. The definition and what the test must do: [testing.md](testing.md#required-tests). A ticket lists its contended write paths ([specs.md](specs.md#tickets)).

## Conditional updates

- A write that is only allowed while a condition holds carries that condition in its own `WHERE` clause, or locks the row first. This applies whenever a concurrent write can change the condition. *(review)*
- A check on an entity loaded earlier is only a fast path that picks the error response. It never replaces the guard in the write. *(review)*
- The UPDATE's row count decides whether the write happened. *(review)*

## Duplicate delivery

- **State-machine transitions** are idempotent. Example: `PAID` → `PAID` is a no-op. *(review)*
- **Event listeners** are idempotent too: see [architecture.md](architecture.md#cross-module-communication).

## Scheduled jobs

- Every `@Scheduled` job is guarded by ShedLock (Postgres provider). *(review)*
- Jobs claim batches with `FOR UPDATE SKIP LOCKED`. *(review)*

## Planned

These apply when the module or setting exists. None does yet.

### Inventory

- Reserve stock with an atomic conditional UPDATE. A row count of 0 means insufficient stock:
  ```sql
  UPDATE stocks SET available = available - :q, reserved = reserved + :q
  WHERE variant_id = :v AND available >= :q
  ```
- Multi-variant reservations update rows in ascending variant-ID order, to avoid deadlocks.
- Reservations are rows (`reservations(checkout_id, variant_id, qty, expires_at, status)`), released or committed by ID.
- Invariant under test: stock is never oversold and `available` never goes negative.

### Vouchers

- The usage limit is enforced with a conditional UPDATE on the counter (`used < max`).
- The per-user limit is enforced with a unique constraint on `voucher_redemptions(voucher_id, user_id)`. The violation is mapped to a domain error.

### Order state transitions

- `@Version` optimistic locking on `Order`.
- A state machine inside the entity rejects invalid transitions.
- An optimistic-lock conflict returns **409** with code `CONCURRENT_MODIFICATION`.
- Automatic retry only for internal/system actors, never for user actions.

### Idempotent requests

- `platform` owns the idempotency store. Its users: `POST /checkout` and payment initiation (the `Idempotency-Key` header is required), and review creation ([ADR-0022](../adr/0022-edges-from-the-module-table-recheck.md)).
- Stored in `idempotency_keys(key, user_id, request_hash, status, response, expires_at)`, with a TTL of 24 hours.
- Responses by case:

  | Case | Response |
  |---|---|
  | Same key + same body | Replay the stored response |
  | Same key + different body | 422, code `IDEMPOTENCY_KEY_REUSED` |
  | Same key, still in progress | 409, code `IDEMPOTENCY_REQUEST_IN_PROGRESS` |

### MoMo IPN

- A unique constraint on the provider's `transId`. A duplicate insert means it was already processed.

### Threads

- Virtual threads on: `spring.threads.virtual.enabled=true`.
- Request-handling code avoids `synchronized` around blocking calls and large `ThreadLocal` values, because they pin or bloat virtual threads.
