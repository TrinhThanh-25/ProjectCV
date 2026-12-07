# ADR (draft): Error codes may be renamed with approval

- Status: Accepted
- Date: 2026-12-07
- Related: [Identity owns accounts and the access token](draft-identity-owns-accounts-and-the-access-token.md) and [One schema and one Flyway history](draft-one-schema-and-one-flyway-history.md), decided in the same refactor (`.scratch/identity-module`).
- Amends: [ADR-0019](0019-error-code-is-the-problem-identity.md) (the rule "a code is never renamed or reused") and api.md#error-code-catalog.

## Context
ADR-0019 says a code is never renamed. The identity-module refactor renames the `user` module to `identity`, and ADR-0019 requires a module's codes to carry the module's prefix, so the account codes (`USER_*`) must become `IDENTITY_*` or the convention test fails. Clients localise by `code`, so a rename breaks them. The user approved the rename on 2026-12-07.

## Decision
- A code is never reused for a different meaning. It MAY be renamed, but only when the developer has explicitly approved it.
- The approval is recorded in two places: the feature spec, with its date, and the body of the commit that renames the codes. That commit has `!` in its title and lists every old and new code.
- The first use is the identity-module rename. Every account code changes its prefix from `USER_` to `IDENTITY_`, and `USER_NOT_FOUND` becomes `IDENTITY_USER_NOT_FOUND`. The three `USER_ADDRESS_*` codes keep their names, because Addresses stay in the `user` module. Statuses and descriptions do not change.
- `USER_*` account codes and `user`-module class names in history records (error-log entries, frozen specs, the text of accepted ADRs) now read as `IDENTITY_*` and `identity`. Those records are not rewritten. An accepted ADR that names the `user` module means the `identity` module for the account concepts.

## Rejected alternatives
- **Keep `USER_*` in the `identity` module:** the convention test takes the required prefix from the module, and a permanent exemption would weaken it.
- **A legacy alias list in the API:** nothing is deployed, so there is no client to keep working.

## Consequences
- The frontend owner updates the code strings. The rename commit body is the list.
- The OpenAPI diff of the rename contains only the `code` enum.
