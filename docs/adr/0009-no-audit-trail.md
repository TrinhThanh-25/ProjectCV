# ADR-0009: No audit trail

- Status: Accepted
- Date: 2026-11-29
- Amended: 2026-12-04, see the note below

## Context
An order status history table and an admin audit log were proposed.

## Decision
- No history tables, no audit log, no Envers.
- Records carry only their standard audit columns.
- If a timeline is needed later, the order module's domain events can rebuild one.

## Rejected alternatives
- **`order_status_history` + `admin_audit_log`:** declined for scope.
- **Hibernate Envers:** declined for scope.

## Note (2026-12-04)
"Standard audit columns" means `created_at`, `updated_at`, `created_by` and `updated_by` ([persistence.md](../standards/persistence.md#tables-and-columns)). They record who last created or changed a row, not a history of changes, so they are not an audit trail. Dropping `created_by`/`updated_by` was rejected: Spring Data auditing already fills them at no cost.
