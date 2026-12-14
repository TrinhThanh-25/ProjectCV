# Concurrency standards

Rationale: [ADR-0008](../adr/0008-database-enforced-concurrency-control.md), [ADR-0029](../adr/0029-conditional-updates-carry-their-guard.md).

- The database is the source of truth for every business invariant. In-JVM locks never guard one. *(review)*
- Every contended write path has a race test against real Postgres ([testing.md](testing.md#required-tests)), and a ticket lists its contended write paths ([specs.md](specs.md#tickets)). *(review)*

## Conditional updates

- A write that is allowed only while a condition holds carries that condition in its own `WHERE` clause, or locks the row first, whenever a concurrent write can change the condition. *(review)*
- A check on an entity loaded earlier only picks the error response. It never replaces the guard in the write. *(review)*
- The UPDATE's row count decides whether the write happened. *(review)*

## Optimistic locking

- Every aggregate root carries `@Version` ([persistence.md](persistence.md#tables-and-columns)). *(review)*
- An optimistic-lock conflict returns 409 `CONCURRENT_MODIFICATION`. *(auto: `ProblemDetailsAdviceTest`, `SecurityFilterChainIT`)*
- Only system actors retry a conflict automatically. A user action is never retried. *(review)*

## Duplicate delivery

- State-machine transitions are idempotent: `PAID` → `PAID` is a no-op. *(review)*
- Event listeners are idempotent ([architecture.md](architecture.md#cross-module-communication)). *(review)*

## Scheduled jobs

- Every `@Scheduled` job is guarded by ShedLock (Postgres provider). *(review)*
- A job that claims rows and then works on them one by one claims them with `FOR UPDATE SKIP LOCKED`. *(review)*
- A job that does its work in one set-based statement needs no claim. *(review)*

## Inventory

- Stock is `stocks(variant_id, available, reserved)`, with `available >= 0` and `reserved >= 0` checked by the database. The Seller's On-hand quantity is `available + reserved`. *(config: `V2026_12_15_0000__create_stocks.sql`)*
- Setting the On-hand quantity is one conditional UPDATE, and a row count of 0 means the quantity is below what Reservations hold (409 `INVENTORY_ON_HAND_BELOW_RESERVED`): *(auto: `StockSetRaceIT`)*
  ```sql
  UPDATE stocks SET available = :onHand - reserved WHERE variant_id = :v AND reserved <= :onHand
  ```
- `InventoryApi` writes join the caller's transaction and fail without one, so a refusal rolls the caller's changes back too. *(review)*

## Planned

These apply when the module or setting exists. None does yet.

### Inventory

- Stock is reserved with an atomic conditional UPDATE, and a row count of 0 means insufficient stock:
  ```sql
  UPDATE stocks SET available = available - :q, reserved = reserved + :q
  WHERE variant_id = :v AND available >= :q
  ```
- A multi-variant reservation updates rows in ascending variant-ID order, to avoid deadlocks.
- Reservations are rows (`reservations(checkout_id, variant_id, qty, expires_at, status)`), released or committed by ID.

### Vouchers

- The usage limit is a conditional UPDATE on the counter (`used < max`).
- The per-user limit is a unique constraint on `voucher_redemptions(voucher_id, user_id)`, whose violation maps to a domain error.

### Order state transitions

- A state machine inside the `Order` entity rejects invalid transitions.

### Idempotent requests

- `platform` owns the idempotency store. Its users: `POST /checkout` and payment initiation (the `Idempotency-Key` header is required), and review creation ([ADR-0022](../adr/0022-edges-from-the-module-table-recheck.md)).
- Stored in `idempotency_keys(key, user_id, request_hash, status, response, expires_at)`, with a TTL of 24 hours.

  | Case | Response |
  |---|---|
  | Same key + same body | Replay the stored response |
  | Same key + different body | 422 `IDEMPOTENCY_KEY_REUSED` |
  | Same key, still in progress | 409 `IDEMPOTENCY_REQUEST_IN_PROGRESS` |

### MoMo IPN

- A unique constraint on the provider's `transId`. A duplicate insert means it was already processed.

### Threads

- Virtual threads on: `spring.threads.virtual.enabled=true`.
- Request-handling code avoids `synchronized` around blocking calls and large `ThreadLocal` values, because they pin or bloat virtual threads.
