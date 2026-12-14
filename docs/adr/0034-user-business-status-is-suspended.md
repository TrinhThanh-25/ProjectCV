# ADR-0034: A User's business status is `SUSPENDED`, not `DISABLED`

- Status: Superseded by [User suspension removed until the admin features](draft-user-suspension-removed-until-the-admin-features.md)
- Date: 2026-12-04

## Context
persistence.md#deletion names each aggregate's business status and gave the user's as `DISABLED`. The admin-user-management spec then settled the domain term: a User's **Account status** is `ACTIVE` or `SUSPENDED`, set by an Admin through a **Suspension** (CONTEXT.md, which lists "Ban flag", "banned" and "deactivated" as terms to avoid). The migration's check constraint and the code use `SUSPENDED`. The standard was left saying `DISABLED`, and the standards win over code, so a later change could follow the standard and split the vocabulary. See [error 0029](../error-log/0029-persistence-standard-says-user-disabled.md).

## Decision
In [persistence.md](../standards/persistence.md#deletion), the user's business status is `SUSPENDED` (with `ACTIVE`), matching CONTEXT.md and the `identity.users.status` check.

This changes one word of a standard. It supersedes no earlier ADR: the old wording came from the original standard, not from an ADR.

## Rejected alternatives
- **Rename the status to `DISABLED`:** it would contradict the agreed domain term and the spec, and need a migration for no gain.
- **Leave the standard as it is:** it keeps a rule that the code breaks, and invites a second name for the same state.

## Consequences
- The standard, CONTEXT.md, the schema and the code use one term.
- Shop and User both use `SUSPENDED`, each in its own module and schema.
