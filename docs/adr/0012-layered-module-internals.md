# ADR-0012: Layered packages inside each module's `internal`

- Status: Accepted
- Date: 2026-11-29
- Amended by: [ADR-0039](0039-dto-mapping-by-record-factories.md) (no `mapper` package)

## Context
ADR-0001 fixed each module's public API vs `internal` split, but not the structure inside `internal`. Layering rules 17 and 18 needed concrete homes for database and external-system access.

## Decision
- `internal` is split into layered packages: `web.{buyer,seller,admin}`, `service`, `entity`, `repository`, `integration`, `mapper`, `config`.
- Only `internal.repository` may use low-level database APIs.
- Only `internal.integration` may use external SDKs and external-system clients.
- `internal.config` may build these clients but performs no business operations.
- Services reach databases and external systems only through repositories and integrations.
- ArchUnit enforces all of this.
- An exception requires the user's explicit approval and its own ADR.
- Rules: [architecture.md](../standards/architecture.md#module-structure).

## Rejected alternatives
- **Hexagonal ports and adapters:** already rejected in ADR-0001.
