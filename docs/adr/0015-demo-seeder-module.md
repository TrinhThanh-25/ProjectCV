# ADR-0015: A `demo` module seeds data through public APIs

- Status: Accepted
- Date: 2026-11-29
- Amended: 2026-12-04, see the note below

## Context
The rebuild starts from an empty database and needs demo data. Each module writes only its own schema ([persistence.md](../standards/persistence.md#schemas-and-ownership)), so one SQL script across schemas would break ownership.

## Decision
- Add a `demo` module that writes only through other modules' `*Api` interfaces. It owns no schema.
- It loads only under the seeder profile. Which profile that is (`local` or a separate `demo`) stays an open decision for the demo seeder milestone.
- It may depend on any business module's public API. No module depends on it.

## Rejected alternatives
- **Per-schema SQL seed migrations:** they bypass the business rules and drift from them.
- **An external script calling the HTTP API:** it works outside the build, so Modulith and ArchUnit cannot check it.

## Note (2026-12-04)
The seeder profile is `demo`, run together with `local` as `local,demo`, so that a normal local start does not seed the planning dataset. It never runs in `prod`. This closes [OD-10](../standards/open-decisions.md).
