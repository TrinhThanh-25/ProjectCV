# ADR-0018: Reference data ships as Flyway migrations

- Status: Accepted
- Date: 2026-11-29

## Context
Some data must exist in every environment before the application is usable, and no endpoint edits it. The first case is the Category tree: sellers can't create Products without it, and there are no admin category endpoints. The `demo` seeder never runs in `prod` (`delivery.md`), so it can't supply this data. ADR-0015 rejected SQL seed migrations, but only for *demo* data, which has to follow business rules.

## Decision
- Reference data (fixed data with no business rules and no editing endpoint, currently only the Category tree) ships as a Flyway migration in the owning module's schema, and runs in every environment.
- A change to reference data is a new migration, like any other.
- Demo data stays in the `demo` module (ADR-0015).

## Rejected alternatives
- **Seed categories through `demo`:** production would have no categories.
- **Admin category endpoints, seeded by hand in production:** new scope for data that rarely changes.
- **Let `demo` run its category step in `prod`:** contradicts `delivery.md`.
