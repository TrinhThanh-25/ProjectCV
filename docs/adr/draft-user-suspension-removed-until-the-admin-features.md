# the draft ADR: User suspension removed until the admin features

- Status: Accepted
- Date: 2026-12-14
- Supersedes: [ADR-0034](0034-user-business-status-is-suspended.md)

## Context
Admin user management gave a User an Account status (`ACTIVE` or `SUSPENDED`), set by an Admin through a Suspension. Every sign-in path, the refresh rotation, Password reset, change password and Email change carried a suspended branch, and each branch needed its own row lock and race test. The seller-shop feature does not use it, and the admin features that would give it a use are planned for later (seller-shop spec, "Removing User suspension").

## Decision
Remove User suspension and reinstatement: the endpoints, the Account status, the suspension time and reason, the `status` filter and fields of the admin list and detail, both events, and the four `IDENTITY_*SUSPEND*` codes. The Account status migration is deleted rather than followed by a drop, since nothing is deployed ([persistence.md](../standards/persistence.md#migrations)). Shop suspension is a separate thing and stays.

## Rejected alternatives
- **Keep it unused:** every auth path keeps a branch and a lock nobody can reach.
- **Drop the columns in a new migration:** nothing is deployed, so the history would only record a feature that never shipped.

## Consequences
- A User can't be blocked from signing in until the admin features bring a design back.
- The accepted risk about a suspended User's token no longer exists.
