# 01: Remove User suspension and reinstatement

> Amended 2026-12-14 after the code review: only the suspend and reinstate endpoints, their events and the codes `IDENTITY_ALREADY_SUSPENDED`, `IDENTITY_NOT_SUSPENDED` and `IDENTITY_ADMIN_NOT_SUSPENDABLE` are removed. The Account status, its migration (frozen on a shared branch), the suspension time and reason, the admin list `status` filter and fields, and every suspended check stay ([the draft ADR](../../../docs/adr/draft-user-suspend-and-reinstate-endpoints-removed.md)). Story 32 and the parts of story 33 and ticket 01 that remove them are void; story 31 stands.

**What to build:** the app no longer has User suspension. Admins keep the user list and detail, but can't suspend or reinstate anyone, and no sign-in path has a suspended case any more. The user decided this in the grilling (Q6, Q10 option b): admin actions are planned for later. This is the groundwork that comes first, so the seller tickets never touch suspension. Covers stories 31–33 (P1).

**Blocked by:** None (can start immediately)

**Status:** ready-for-agent

Spec: [Seller shop](../spec.md) (Removing User suspension)

- [ ] Before deleting, list every use of Suspension, Reinstatement, `SUSPENDED`, `AccountStatus`, `isSuspended`, `UserSuspendedEvent` and `UserReinstatedEvent` in `src/` and `docs/`. Stop and ask if anything outside `identity` and its tests depends on them (`notification` was checked: it does not).
- [ ] `identity` loses:
  - the suspend and reinstate endpoints and their request body;
  - Account status, the suspension time and the reason on the User;
  - the `status` filter and the suspension fields of the admin user list and detail;
  - both events;
  - the four codes `IDENTITY_ACCOUNT_SUSPENDED`, `IDENTITY_ALREADY_SUSPENDED`, `IDENTITY_NOT_SUSPENDED` and `IDENTITY_ADMIN_NOT_SUSPENDABLE`.
- [ ] The suspended branches go from sign-in, refresh rotation, Session queries, Google sign-in, Password reset, change password and Email change. Every other check in those paths stays as it is.
- [ ] The migration that added Account status is deleted (edited in place: nothing is deployed). `IdentityDb` loses its suspension helpers.
- [ ] Tests of suspended behaviour only are deleted, each named in the commit message: `AdminSuspensionIT`, `SuspensionRaceIT`, `PasswordResetSuspendedIT`, and the suspended cases inside `EmailChangeClearedIT`, `EmailChangeClearedRaceIT`, `EmailChangeRefusalsIT`, `GoogleSignInIT`, `GoogleLinkExistingUserIT`, `AdminUserListIT` and `AdminUserDetailIT`. Every other assertion in those classes stays (testing.md#test-integrity).
- [ ] Documents changed in the same commit:
  - CONTEXT.md: Suspension, Reinstatement and Account status are removed, and **Shop suspension** stays.
  - security.md: the accepted risk about a suspended User's token goes.
  - persistence.md#deletion: the user's business status goes.
  - A new ADR, "User suspension removed until the admin features", and a "Superseded by" line on ADR-0034.
  - A dated "superseded in part" note at the top of `.scratch/admin-user-management/spec.md`.
  - The regenerated OpenAPI spec.
- [ ] `./mvnw verify` is green.

**Contended writes:** none (this removes the suspension guards and adds no write)

| Requirement | Test |
|---|---|
| Story 31 | `OpenApiDriftIT` (the paths are gone from the committed spec), `AdminUserListIT.suspensionEndpointsAreGone` (an Admin gets 404 `NOT_FOUND` on both) |
| Story 32 | `AdminUserListIT`, `AdminUserDetailIT` (no suspension fields, `?status=` ignored) |
| Story 33 | The existing auth, refresh, Google, reset, change-password and Email change ITs, with only their suspended cases removed |
| NFR: no check weakened apart from suspension | Review of the diff against the deleted-test list above |
| Required test: secured endpoint, 401 | `SecuredEndpointsIT` (unchanged) |
