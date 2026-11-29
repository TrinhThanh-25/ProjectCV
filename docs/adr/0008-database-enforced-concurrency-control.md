# ADR-0008: Database-enforced concurrency control

- Status: Accepted
- Date: 2026-11-29

## Context
The contended resources are last-unit stock, limited vouchers, concurrent order transitions, duplicate requests, and duplicate MoMo IPNs.

## Decision
- Atomic conditional UPDATEs for stock and voucher counters.
- Unique constraints for per-user limits and provider transaction IDs.
- `@Version` plus an entity state machine for orders.
- A required `Idempotency-Key` header on checkout and on payment initiation.
- ShedLock for scheduled jobs.
- In-JVM locks never guard an invariant.
- Every hot spot is proven by a concurrency test against real Postgres.
- Rules: [concurrency.md](../standards/concurrency.md).

## Rejected alternatives
- **Read-then-write with `SELECT ... FOR UPDATE` for stock:** longer lock time than a conditional UPDATE.
- **Optimistic retry for stock:** retry storms on popular items.
- **`SERIALIZABLE` isolation:** broad serialization failures to handle, where targeted constraints suffice.
