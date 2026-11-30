# Accounts and auth

Status: agreed with the user (2026-11-30), grilled over two rounds. Every recommendation was accepted.
Roadmap: step 1 of [the backend rebuild roadmap](../backend-rebuild/spec.md#6-implementation-order-and-feature-folders)
Blocked by: bootstrap ([Define the project bootstrap requirements](../backend-rebuild/issues/06-define-bootstrap-requirements.md))

The first vertical slice. The `user` module is born here, with register, login, refresh, logout, the sessions list, change password and login lockout. Bucket4j is born in `platform`, with the auth values. Every later feature relies on the signed-in `CurrentUser` and roles this feature provides.

Sources: dispositions in [ticket 07](../backend-rebuild/issues/07-dispose-accounts-and-identity.md), order in [ticket 17](../backend-rebuild/issues/17-decide-implementation-order.md), what this feature must settle in [ticket 18](../backend-rebuild/issues/18-define-feature-planning-boundaries.md). The rules are in [security.md](../../docs/standards/security.md#authentication) and [ADR-0006](../../docs/adr/0006-jwt-with-rotating-refresh-tokens.md). This spec doesn't restate them; it records what this feature decided on top of them.

## Scope

**In:** register, login, refresh, logout, sessions list (list, revoke one, revoke the others), change password, login lockout, Bucket4j and the auth limit values, the Session cleanup job, `UserRegisteredEvent`.

**Not in this feature:**
- Email verification and password reset: step 2, `email-verification-and-reset`. This feature only sets the reset request's rate limit values.
- Account status and admin user management: step 3. No status column here.
- Profile, `GET /api/v1/me`, avatar: step 5.
- Seller registration and how a new role reaches live tokens (open items 4 and 9): step 6.
- Google sign-in: step 19.

## Decisions

### What this feature settled

| # | Decision | Recorded in |
|---|---|---|
| 1 | The User table is `identity.users` (open item 1). | [persistence.md](../../docs/standards/persistence.md#tables-and-columns) |
| 2 | Change password belongs to this feature (ticket 17 left it unplaced). | this spec |
| 3 | The access JWT carries `sid`, the Session ID. Claims: `sub`, `roles`, `sid`, `iss`, `iat`, `exp`, no PII. | [security.md](../../docs/standards/security.md#access-token) |
| 4 | The `X-Client-Type: mobile` header selects mobile delivery; anything else is a browser. | [security.md](../../docs/standards/security.md#token-delivery) |
| 5 | Endpoints as listed below. | this spec |
| 6 | Register takes `email`, `password`, `displayName`. Password: 8–128 characters, no composition rules, no breached-password check. | this spec |
| 7 | A taken email returns 409 `USER_EMAIL_TAKEN`. Register keeps signing the user in, so enumeration is accepted and held back by rate limits. | this spec |
| 8 | Emails are trimmed and lowercased on the way in; uniqueness is on that value. Dots and plus-tags are kept. | this spec |
| 9 | Login lockout: per account, 5 consecutive failures, fixed 15 minutes, reset on success, state kept on `identity.users`. 423 `USER_LOGIN_LOCKED` with `Retry-After`. An unknown email gets the same 401 after a dummy hash. | [security.md](../../docs/standards/security.md#abuse-protection) |
| 10 | Auth Bucket4j values, as configuration properties. | [security.md](../../docs/standards/security.md#abuse-protection) |
| 11 | A sessions list entry is `id`, `createdAt`, `lastUsedAt`, `userAgent`, `current`. No IP is stored. No cap on Sessions per User. | this spec |
| 12 | Session lifetime slides: each rotation gives another 30 days. | [security.md](../../docs/standards/security.md#refresh-token) |
| 13 | No grace window on refresh reuse. Clients must run one refresh at a time. | [security.md](../../docs/standards/security.md#refresh-token) |
| 14 | The cleanup job runs daily under ShedLock and deletes Sessions that expired or were revoked more than 30 days ago, with their tokens. | this spec |
| 15 | Register publishes `UserRegisteredEvent(userId, email, displayName, registeredAt)`, with no token. No `email_verified` or status columns yet: each is born with its own feature. | this spec |
| 16 | Signing keys are a list with one active `kid`. `local` generates an ephemeral key pair when none is configured. | [security.md](../../docs/standards/security.md#secrets) |
| 17 | Login, register and refresh return `{accessToken, tokenType: "Bearer", expiresIn}`, plus `refreshToken` for mobile only. No user object. | this spec |
| 18 | A wrong current password on change password is 422 `USER_CURRENT_PASSWORD_INCORRECT` and counts toward the login lockout. No new Bucket4j limit. | [security.md](../../docs/standards/security.md#abuse-protection) |
| 19 | Revocation isn't checked per request: an access token lives out its 15 minutes. | [security.md](../../docs/standards/security.md#access-token) |

No ADR: every decision resolves an open item or adds detail to an existing rule, and none reverses one.

## Endpoints

| Method and path | Auth | Success | Notes |
|---|---|---|---|
| `POST /api/v1/auth/register` | public | 201, token response | Grants `BUYER`, opens a Session, publishes `UserRegisteredEvent`. |
| `POST /api/v1/auth/login` | public | 200, token response | Opens a Session. Lockout and rate limits apply. |
| `POST /api/v1/auth/refresh` | refresh token (cookie, or body for mobile) | 200, token response | Rotates the token and slides the Session's expiry. On any failure, also clears the cookie. |
| `POST /api/v1/auth/logout` | access token | 204 | Revokes the Session in `sid` and clears the cookie. |
| `POST /api/v1/me/password` | access token | 204 | Body: `currentPassword`, `newPassword`. Revokes every other Session. The current one keeps working, with no new tokens. |
| `GET /api/v1/me/sessions` | access token | 200 | The caller's active Sessions. |
| `DELETE /api/v1/me/sessions/{id}` | access token | 204 | Revokes one Session. Revoking the current one acts as logout and clears the cookie. |
| `DELETE /api/v1/me/sessions` | access token | 204 | Revokes every Session except the current one. |

A browser client gets the refresh token as the cookie described in security.md, and it's never in the body. A Set-Cookie with the refresh path can clear the cookie from any auth response.

## Error codes

Declared in the `user` module's enum ([api.md](../../docs/standards/api.md#error-code-catalog)).

| Code | Status | When |
|---|---|---|
| `USER_EMAIL_TAKEN` | 409 | Register with an email that's already in use. |
| `USER_INVALID_CREDENTIALS` | 401 | Wrong email or password at login. |
| `USER_LOGIN_LOCKED` | 423 | Login lockout is active. Comes with `Retry-After`. |
| `USER_REFRESH_TOKEN_INVALID` | 401 | The refresh token is missing, unknown, expired, revoked or reused. |
| `USER_CURRENT_PASSWORD_INCORRECT` | 422 | Change password with the wrong current password. |
| `USER_SESSION_NOT_FOUND` | 404 | The Session is unknown or belongs to another User. |

Cross-cutting codes used: `VALIDATION_FAILED`, `AUTHENTICATION_REQUIRED`, `RATE_LIMITED`.

## Events

- `UserRegisteredEvent(userId, email, displayName, registeredAt)`, in `user`'s public API. Nothing consumes it yet. `notification` projects it into its recipient directory in step 2.

## Client requirements

- Run one refresh at a time across tabs (for example a lock or a BroadcastChannel), because a second refresh with the same token signs the user out.
- Keep the access token in memory. Send `X-Client-Type: mobile` from mobile apps.

## Issues

| # | Issue | Blocked by |
|---|---|---|
| 01 | [Register and login](issues/01-register-and-login.md) | bootstrap |
| 02 | [Refresh with rotation and reuse detection](issues/02-refresh-rotation-and-reuse.md) | 01 |
| 03 | [Logout and the sessions list](issues/03-logout-and-sessions-list.md) | 01 |
| 04 | [Change password](issues/04-change-password.md) | 01, 05 |
| 05 | [Login lockout](issues/05-login-lockout.md) | 01 |
| 06 | [Auth rate limits with Bucket4j](issues/06-auth-rate-limits.md) | 01 |
| 07 | [Session cleanup job](issues/07-session-cleanup-job.md) | 01 |

Every issue is done when the "Done means" list in `CLAUDE.md` holds.
