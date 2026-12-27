# Admin user management

> Superseded in part, 2026-12-14: the suspend and reinstate endpoints, their two events and the codes `ALREADY_SUSPENDED`, `NOT_SUSPENDED` and `ADMIN_NOT_SUSPENDABLE` were removed by [the draft ADR](../../docs/adr/draft-user-suspend-and-reinstate-endpoints-removed.md). The Account status, its checks, the list, detail and Admin bootstrap parts stand.

Status: done. Frozen as a record on 2026-12-05 (specs.md#lifecycle): every ticket is closed with its tests named, after the standards review. A later behaviour change updates the standards and CONTEXT.md.
Agreed with the user (2026-11-30) over two rounds of grilling (17 questions). Every recommendation was accepted.
Roadmap: step 3 of [the backend rebuild roadmap](../backend-rebuild/spec.md#6-implementation-order-and-feature-folders)
Blocked by: [Accounts and auth](../accounts-and-auth/spec.md) (step 1) and [Email verification and password reset](../email-verification-and-reset/spec.md) (step 2).
Rules: [security.md](../../docs/standards/security.md#authorization), [api.md](../../docs/standards/api.md#pagination), [ADR-0009](../../docs/adr/0009-no-audit-trail.md). Terms: [CONTEXT.md](../../CONTEXT.md).

This spec is written as if nothing is built. Each issue is verified against the existing code when it is picked up, and the code is updated where it differs.

## Problem Statement

Users can register, sign in and verify their email, but nobody runs the platform. There is no Admin: nothing grants the `ADMIN` role, so every `/api/v1/admin/**` route that later features add would be unreachable. When a User abuses the marketplace (spam, fraud, a compromised account), nobody can stop them signing in, and an operator can't even look up who a User is without querying the database.

## Solution

The platform's operator names the first Admins in configuration. A User whose email is on that list, and verified, holds the `ADMIN` role.

An Admin can:
- list and search Users, filtered by role, Account status and whether the email is verified;
- view one User's detail, including any Suspension and Login lockout;
- suspend a User, giving a reason;
- reinstate a suspended User.

A Suspension ends every Session of that User and stops them signing in, by password or by Password reset. Access tokens already issued run out within 15 minutes. A Suspension changes nothing else about the User: their Shop, Orders and Reviews are decided by the features that own them. `user` publishes an event on each Suspension and Reinstatement for those features to use.

## User Stories

### Becoming an Admin
1. As the platform's operator, I want to list Admin emails in configuration, so that the first Admins exist without any API that grants `ADMIN`.
2. As a User whose email is on the list, I want `ADMIN` granted only once my email is verified, so that someone who registers my address before I do can't become Admin.
3. As a User on the list, I want `ADMIN` granted as soon as I complete Email verification or a Password reset, and at startup if I'm already verified, so that no restart is needed after I register.
4. As an operator, I want granting to be safe to repeat and to run on several instances, so that a restart or a second instance never duplicates a role.
5. As an operator, I want removing an email from the list to leave the role in place, so that a typo in configuration never removes an Admin. Removing an Admin is a documented SQL step.
6. As a newly granted Admin, I want the role in my access token at the next refresh, so that I don't have to log in again.

### Suspending and reinstating
7. As an Admin, I want to suspend a User with a reason, so that they can no longer sign in.
8. As an Admin, I want a Suspension to revoke every Session of that User, so that their devices stop refreshing.
9. As a suspended User, I want a login with the right password to tell me my account is suspended, so that I know why I can't get in.
10. As the platform, I want a suspended User's wrong password to answer like any wrong password and count toward the Login lockout, so that suspension is revealed only to someone who knows the password.
11. As the platform, I want a suspended User refused at change password, so that a still-valid access token can't be used to change it.
12. As an Admin, I want to reinstate a suspended User, so that they can sign in again.
13. As an Admin, I want suspending a suspended User, or reinstating an active one, to answer with a conflict, so that a double click can't silently overwrite the first reason.
14. As an Admin, I want an Admin (including me) refused as a suspension target, so that Admins can't lock each other, or the last Admin, out of the platform.
15. As an Admin, I want an unknown User ID to answer "not found", so that I know I mistyped it.
16. As the platform, I want a Suspension and a refresh that happen at the same moment to never leave the User with a working Refresh token, so that suspension can't be raced.
17. As another module, I want `UserSuspendedEvent` and `UserReinstatedEvent` with the User ID and the time, and without the reason, so that I can react later without calling `user`.

### Password reset while suspended
18. As the platform, I want a reset request for a suspended User to answer exactly like any other request and send no email, so that a reset can't be used to get back in.
19. As the platform, I want a Reset link issued before a Suspension to be refused with the suspended answer, so that an old link can't sign a suspended User back in.

### Finding Users
20. As an Admin, I want to search Users by part of their email or display name, ignoring case, so that I can find someone from a support message.
21. As an Admin, I want to filter by role, Account status and email verification, so that I can, for example, list every suspended Seller.
22. As an Admin, I want the list newest first by default, or sorted by email, in pages, so that I can browse a large number of Users.
23. As an Admin, I want each row to show the User's ID, email, display name, roles, Account status, whether the email is verified, and when they registered, so that I can tell Users apart.
24. As an Admin, I want one User's detail to add the Suspension time and reason, any active Login lockout, and when the User was last active, so that I can answer a support question.

### Priorities and independent tests

Per [specs.md](../../docs/standards/specs.md#user-stories). A row covers the stories it lists; each is checked alone without the lower-priority rows built.

| Stories | Priority | Independent test |
|---|---|---|
| 7–10, 12, 15 | P1 | Arrange an Admin with `IdentityDb`, suspend a registered User over HTTP, then check that their login gets 403, their refresh fails, and that after Reinstatement a login works again. |
| 1–4 | P1 | Configure an email, register and verify it, then refresh and check `ADMIN` in the token; restart the check and see one role row. |
| 20–23 | P1 | Arrange Users with known emails, roles and status, then call the list with each filter, sort and page, and check the rows and page metadata. |
| 5, 6 | P2 | Remove an email from the configuration, rerun the startup check, and see `ADMIN` kept; refresh after a grant and see the role. |
| 11, 13, 14, 16, 17 | P2 | Change password with a suspended User's access token; suspend twice; suspend an Admin; suspend in parallel with a refresh; capture the events. |
| 18, 19 | P2 | Suspend a User, request a reset and see no email; suspend after a reset request and submit the captured link. |
| 24 | P2 | Suspend and lock a User, then read their detail and check every field. |

## Non-Functional Requirements

| Area | Requirement | Tested by |
|---|---|---|
| Security | Every `/api/v1/admin/**` route needs `ADMIN`. A `BUYER` or `SELLER` gets 403 `ACCESS_DENIED`, and no token gets 401 `AUTHENTICATION_REQUIRED`. | API tests per endpoint. |
| Security | The Suspension reason never appears in a non-admin response or in an event (stories 9, 17). | API test on the login 403 body; event capture. |
| Security | `ADMIN` is granted only to a verified email on the configured list (story 2). | IT with an unverified listed email. |
| Security | A suspended User's access token keeps working for at most its remaining lifetime (15 minutes). This is an accepted risk, written in security.md. | Review. |
| Concurrency | Suspension and refresh never both succeed for one Session (story 16). Granting `ADMIN` twice leaves one role row (story 4). | Parallel-request IT; repeated grant IT. |
| Limits | None on admin endpoints: only Admins can call them, and Caddy's per-IP limits cover the edge. Request fields: `reason` 1–500 characters, `q` at most 100 characters, `size` at most 100. | Validation ITs. |
| Performance | The search uses a trigram index on the email and display name, so it doesn't scan the whole table. | Review of the migration and the query plan. |
| Retention | The Suspension reason and time are cleared on Reinstatement. No history is kept (ADR-0009). | Detail IT after Reinstatement. |
| Observability | A Suspension and a Reinstatement are logged at INFO with the target User ID and the Admin's User ID, never the reason or the email. | Review. |

## Implementation Decisions

### Modules
- **`user`** gains Account status, Suspension and Reinstatement, the admin user list and detail, the Admin bootstrap, two events and five error codes. It serves `/api/v1/admin/users/**` from its `web.admin` package. No new module edge is needed.
- `UserSuspendedEvent` and `UserReinstatedEvent` are in `user`'s public API, with no consumer yet.

### Settled in grilling

| # | Decision | Recorded in |
|---|---|---|
| 1 | Account status is `ACTIVE` or `SUSPENDED`. There is no ban and no self-deactivation. | [CONTEXT.md](../../CONTEXT.md) |
| 2 | In scope: list, search, detail, suspend, reinstate. Role management, lifting a Login lockout, revoking Sessions alone, editing profiles, deleting and creating Users are rejected. | this spec |
| 3 | The first Admins come from a configuration list of emails. A User on it gets `ADMIN` once their email is verified. Removing an email keeps the role. | [security.md](../../docs/standards/security.md#authorization) |
| 4 | Login checks the lockout, then the password. A wrong password is the usual 401 and counts toward the lockout. The right password for a suspended User is 403 `USER_ACCOUNT_SUSPENDED`, and no Session opens. | [security.md](../../docs/standards/security.md#login-and-account) |
| 5 | Access tokens are not cut by Suspension: they live out at most 15 minutes. Accepted risk. | [security.md](../../docs/standards/security.md#access-token) |
| 6 | A Suspension stores `suspendedAt` and a required reason on the User. Only Admins see them, and Reinstatement clears them. | this spec |
| 7 | Suspension only stops sign-in. Its effect on a Seller's Shop is for `seller-shop` (step 6), and on open Orders for `order-lifecycle`. | this spec |
| 8 | A reset request for a suspended User answers 202 like any other and sends nothing. A Reset link submitted while suspended is 403 `USER_ACCOUNT_SUSPENDED` and changes nothing. | this spec |
| 9 | No email is sent on Suspension or Reinstatement. | this spec |
| 10 | The list searches with `q`, filters on `role`, `status` and `emailVerified`, sorts on `createdAt` (default, newest first) or `email`, with offset pages. | this spec |
| 11 | Suspend and reinstate are two `POST` action endpoints. Repeating one is 409. | this spec |
| 12 | An Admin can't be suspended, including by themselves: 422 `USER_ADMIN_NOT_SUSPENDABLE`. | [security.md](../../docs/standards/security.md#authorization) |
| 13 | The detail adds `suspendedAt`, `suspensionReason`, `loginLockedUntil` and `lastActiveAt`. | this spec |
| 14 | The Admin list is checked at startup, and when a User completes Email verification or a Password reset. | this spec |
| 15 | Suspension and refresh both update the Session row with `WHERE revoked_at IS NULL`, and refresh checks the status in its transaction. | this spec |
| 16 | The events are `UserSuspendedEvent(userId, suspendedAt)` and `UserReinstatedEvent(userId, reinstatedAt)`. | this spec |
| 17 | Admin endpoints have no Bucket4j limits. | [security.md](../../docs/standards/security.md#abuse-protection) |

No ADR is needed: every decision fills in something left open by ticket 07, step 2 or the standards, and none reverses an earlier one. ADR-0009 holds, because the Suspension fields are current state, not history.

### Endpoints

| Method and path | Auth | Success | Errors |
|---|---|---|---|
| `GET /api/v1/admin/users` | `ADMIN` | 200, an offset page of rows | 400 `VALIDATION_FAILED` |
| `GET /api/v1/admin/users/{id}` | `ADMIN` | 200, the detail | 404 `USER_NOT_FOUND` |
| `POST /api/v1/admin/users/{id}/suspend` `{reason}` | `ADMIN` | 204 | 400, 404, 409 `USER_ALREADY_SUSPENDED`, 422 `USER_ADMIN_NOT_SUSPENDABLE` |
| `POST /api/v1/admin/users/{id}/reinstate` | `ADMIN` | 204 | 404, 409 `USER_NOT_SUSPENDED` |

- **List query:**
  - `q`, optional, 1–100 characters after trimming. It matches part of the email or the display name, ignoring case.
  - `role` (`BUYER`, `SELLER`, `ADMIN`), `status` (`ACTIVE`, `SUSPENDED`) and `emailVerified` (boolean), all optional and combined with AND.
  - `sort` is `createdAt,desc` by default, or `createdAt,asc`, `email,asc` or `email,desc`. Any other field is 400. Ties break on the ID.
  - `page` and `size` per [api.md](../../docs/standards/api.md#pagination).
- **List row:** `id`, `email`, `displayName`, `roles`, `status`, `emailVerified`, `createdAt`.
- **Detail:** the row plus `suspendedAt` and `suspensionReason` (null while `ACTIVE`), `loginLockedUntil` (null unless a lockout is active now), and `lastActiveAt` (the latest `last_used_at` of the User's Sessions still stored, or null).
- **Suspend body:** `reason`, required, 1–500 characters after trimming.

### Error codes
They are declared in the `user` module's enum ([api.md](../../docs/standards/api.md#error-code-catalog)).

| Code | Status | When |
|---|---|---|
| `USER_ACCOUNT_SUSPENDED` | 403 | Login with the right password, change password, or a Reset link submit, for a suspended User. |
| `USER_NOT_FOUND` | 404 | An admin route with an unknown User ID. |
| `USER_ALREADY_SUSPENDED` | 409 | Suspend a User who is already suspended. |
| `USER_NOT_SUSPENDED` | 409 | Reinstate a User who is `ACTIVE`. |
| `USER_ADMIN_NOT_SUSPENDABLE` | 422 | Suspend a User who holds `ADMIN`, including the caller. |

The cross-cutting codes used are `VALIDATION_FAILED`, `AUTHENTICATION_REQUIRED` and `ACCESS_DENIED`.

### Schema
Expand-only migrations in schema `identity`:
- `users` gains `status` (not null, default `ACTIVE`, checked to `ACTIVE` or `SUSPENDED`), `suspended_at` and `suspension_reason`. A check keeps both null exactly when the status is `ACTIVE`.
- The `pg_trgm` extension, and GIN trigram indexes on the email and on `lower(display_name)`.
- An index for the default sort on `created_at`.

### Behaviour that needs care
- **Suspension** runs in one transaction:
  1. a conditional update sets the status, time and reason `WHERE status = 'ACTIVE'`, and zero rows means 409 (or 404 when the User doesn't exist);
  2. the target's roles are checked first, so an Admin is refused before anything changes;
  3. every Session is revoked with `UPDATE sessions SET revoked_at = now WHERE user_id = ? AND revoked_at IS NULL`;
  4. `UserSuspendedEvent` is published.
- **Refresh** marks its Session used with `WHERE revoked_at IS NULL` and reads the User's status in the same transaction. A suspended status fails like a revoked Session (`USER_REFRESH_TOKEN_INVALID`). Because both write the same Session row, Postgres orders them: a refresh that goes second fails, and a refresh that goes first has its new token revoked by the Suspension.
- **Reinstatement** is a conditional update `WHERE status = 'SUSPENDED'` that clears the time and reason, then publishes `UserReinstatedEvent`. It doesn't restore Sessions or touch the Login lockout.
- **Login** order: rate limit, lockout, password, then status. No Session opens for a suspended User. Change password follows the same order.
- **Password reset:**
  - the request skips publishing for a suspended User but does comparable work, so its timing matches;
  - the submit checks the status before changing anything, and doesn't consume the link.
- **The Admin bootstrap:**
  - Property `marketplace.admin.bootstrap-emails`, a list, empty by default. Each entry is normalised like a login email.
  - On `ApplicationReadyEvent`, every `ACTIVE` User with a listed email and a verified email gets `ADMIN`.
  - Completing Email verification or a Password reset runs the same check for that User, in the same transaction.
  - The grant is an `INSERT … ON CONFLICT DO NOTHING`, so repeats and parallel instances are safe.
  - A suspended User is skipped. They can't be suspended once they are Admin, so this only applies to a User suspended before being listed.
- **Logging:** Suspension and Reinstatement log the target and acting User IDs at INFO. The reason and emails are never logged.

## Testing Decisions

### What a good test is here
A test checks what a client sees: the HTTP status, the Problem Details `code`, the list and detail bodies, and whether login, refresh or change password still work for the target User afterwards. Suspension revoking Sessions is proven by a refresh failing, not by reading `revoked_at`. The database is read directly only to arrange state nothing outside can set up: making a User an Admin, and arranging Users for the list tests.

### Seams
1. **The HTTP API in the full app.** This covers every story.
   - Tests use `@IntegrationTest` with `MockMvc` on the shared Postgres container, and the movable test clock from step 2.
   - `IdentityDb` gains a helper to grant `ADMIN` directly, and `AuthSupport` gives an Admin's access token.
   - The reset stories use the recording `MailSender` from step 2.
2. **The bootstrap check called directly** with a chosen list, as well as at context start with the `test` profile's list. No restart is needed.
3. **Event capture** with Modulith's published-events assertions, for stories 17 and 18.

### Conventions
- Follow [testing.md](../../docs/standards/testing.md) and the conventions in [accounts-and-auth](../accounts-and-auth/spec.md#conventions).
- Tables are truncated between tests ([testing.md](../../docs/standards/testing.md#infrastructure)). A list test still registers Users with a unique marker in their email or display name and searches with `q` for that marker, so it does not depend on what other tests left behind.
- The suspend-vs-refresh race (story 16) is tested with real parallel requests, repeated enough times to hit both orders.
- Every admin endpoint has a test that a `BUYER` and a `SELLER` get 403, and an anonymous caller gets 401.

### Modules tested and prior art
- **`user`, through the API.** One test class per issue. Prior art: `RegisterAndLoginIT`, `LoginLockoutIT`, `ChangePasswordIT`, and the step 2 reset tests.
- The `ModularityTest` architecture test must still pass. No new edge is added.

## Out of Scope

- What a Suspension does to a Seller's Shop: `seller-shop` (step 6). To open Orders: `order-lifecycle` (steps 11–13).
- Google sign-in refusing a suspended User: already specified in [google-sign-in](../google-sign-in/spec.md) (decision 9), using `USER_ACCOUNT_SUSPENDED`.
- Emails on Suspension or Reinstatement: rejected for now; the 403 at login tells the User.
- A permanent ban, self-deactivation and account deletion: rejected. A ban is a Suspension nobody lifts, and deletion needs an erasure design nobody owns yet.
- Granting or removing roles through the API, creating or deleting Users, editing a User's profile: rejected.
- Lifting a Login lockout or revoking a User's Sessions without suspending: rejected, because a Password reset and a Suspension already do these.
- Cutting live access tokens on Suspension (a per-request status check or a deny-list): rejected, as in accounts-and-auth decision 19.
- A Suspension history or admin audit log: rejected by ADR-0009.
- Rate limits on admin endpoints: rejected (decision 17).

## Issues

| # | Issue | Blocked by |
|---|---|---|
| 01 | [Suspend and reinstate a User](issues/01-suspend-and-reinstate.md) | — |
| 02 | [Admins from configuration](issues/02-admins-from-configuration.md) | 01 |
| 03 | [List and search Users](issues/03-list-and-search-users.md) | 01 |
| 04 | [User detail](issues/04-user-detail.md) | 03 |
| 05 | [Password reset while suspended](issues/05-password-reset-while-suspended.md) | 01 |

Issues 01–03 cover the P1 stories. Every issue is done when the "Done means" list in `CLAUDE.md` holds. When an issue is picked up, check the existing code against it and update the code where it differs.

## Further Notes

- Story 11 (change password refused while suspended) follows from decisions 4 and 5. Sessions are revoked, but an access token can still reach `/api/v1/me/password` for up to 15 minutes.
- A User created verified by Google sign-in (step 19) gets `ADMIN` at the next startup check. Step 19 may also run the check when it creates or verifies a User.
