# User suspend and reinstate endpoints removed until the admin features

- Status: Accepted
- Date: 2026-12-14
- Amends: [ADR-0034](0034-user-business-status-is-suspended.md)

## Context
Admin user management let an Admin suspend and reinstate a User through two endpoints. The seller-shop feature does not use them, and the admin features that would give them a use are planned for later (seller-shop spec, "Removing User suspension"). The Account status migration had already been merged into a shared integration branch, so it is frozen ([persistence.md](../standards/persistence.md#migrations)).

## Decision
Remove only the act of suspending and reinstating: `POST /api/v1/admin/users/{id}/suspend` and `/reinstate`, their service, the `UserSuspendedEvent` and `UserReinstatedEvent` events, and the codes `IDENTITY_ALREADY_SUSPENDED`, `IDENTITY_NOT_SUSPENDED` and `IDENTITY_ADMIN_NOT_SUSPENDABLE`. The Account status stays: its column and migration, the suspension time and reason, the admin list `status` filter and fields, and every check that refuses a `SUSPENDED` User with `IDENTITY_ACCOUNT_SUSPENDED`. Shop suspension is a separate thing and stays.

## Rejected alternatives
- **Remove the Account status too, deleting its migration:** the migration is frozen on a shared branch, and the admin features will need the status and its checks back.
- **Keep the endpoints:** they would ship an admin action no planned feature designs or needs yet.

## Consequences
- No API sets a User `SUSPENDED`. An operator who must block a User does it by hand ([docs/runbooks/admin.md](../runbooks/admin.md)), and every check refuses them as before.
- The admin features bring the endpoints back with their own spec.
