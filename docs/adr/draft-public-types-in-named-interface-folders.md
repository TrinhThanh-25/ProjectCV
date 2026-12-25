# ADR (draft): A module's public types live in named-interface folders, not in its root package

- Status: Accepted
- Date: 2026-12-14
- Supersedes: the architecture.md rules "a module's public API lives in its root package" and "a module's root package holds only `*Api`, `*Event` and `*ErrorCode` types, `package-info`, and records".
- Amends: [ADR-0037](0037-module-edges-declared-in-code.md) (edges now name named interfaces, `identity::api` instead of `identity`), [Identity owns accounts and the access token](draft-identity-owns-accounts-and-the-access-token.md) (`UserId` leaves `identity::events` for `identity::id`, and `identity::events` is renamed `identity::event`), and [ADR-0025](0025-user-depends-on-platform.md) (its root-package naming note).

## Context
Each module's root package mixed service interfaces, events, typed IDs, error codes and view records: `identity` had 17 files there. Spring Modulith exposes a module's root package by default and hides its sub-packages, so the public types had stayed flat. Named interfaces were declared type by type (`@NamedInterface("events")` on each event and on `UserId`), which is easy to miss when a type is added.

## Decision
- A module's public types live in sub-packages of its root, one per kind. Each sub-package's `package-info.java` declares it a named interface named after the folder:
  - `api`: `*Api` interfaces and the records and enums they take or return (`identity.api.Role`).
  - `event`: event records.
  - `id`: typed IDs (records implementing `TypedId`).
  - `exception`: the module's `*ErrorCode` enum.
  - `profile`: `identity`'s `ProfileApi` (the Profile writes), kept apart from `api` because only `user` may depend on it. Its read side, `ProfileReadApi` and `ProfileView`, is `profile-read`, open to every module.
- The root package holds only `package-info.java`.
- `allowedDependencies` names each named interface a module uses (`identity::api`, `identity::id`), never a bare module name.
- `@ConfigurationProperties` records live in `internal.config.properties`, beside the configuration classes that bind them.

## Rejected alternatives
- **Keep the flat root package:** what Spring Modulith expects by default, but the root grows with every module and the kinds blur.
- **Sub-packages without named interfaces:** Spring Modulith treats them as internal, so every other module's access would fail `ModularityTest`.
- **One `api` named interface holding everything public:** shorter edge lists, but `notification` could then reach `CurrentUserApi` and `ProfileApi`, which the event-only rule forbids.

## Consequences
- A module's edges are finer: `notification` depends on `identity::event` and `identity::id` only, and `ModularityTest` checks that.
- `ArchitectureRulesTest.publicTypesLiveInTheirNamedInterface` checks that each public type sits in the folder for its kind and that the root holds nothing else.
- A new public kind needs a new folder, a named interface and a line in architecture.md.
