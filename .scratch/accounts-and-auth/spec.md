# Accounts and auth

Status: living (specs.md#lifecycle). Tickets 01–08 are done. Ticket 09 stays open on one undecided point (standards review S16 / SPEC-13), so the spec is not frozen.
Agreed with the user (2026-11-30) over three rounds of grilling. Every recommendation was accepted. The third round reconciled the glossary and the standards with each other, and added decisions 20–22.
Roadmap: step 1 of [the backend rebuild roadmap](../backend-rebuild/spec.md#6-implementation-order-and-feature-folders)
Blocked by: bootstrap ([Define the project bootstrap requirements](../backend-rebuild/issues/06-define-bootstrap-requirements.md))
Rules: [security.md](../../docs/standards/security.md#authentication), [ADR-0006](../../docs/adr/0006-jwt-with-rotating-refresh-tokens.md), [ADR-0025](../../docs/adr/0025-user-depends-on-platform.md). Terms: [CONTEXT.md](../../CONTEXT.md).

This spec is written as if nothing is built. Each issue is verified against the existing code when it is picked up, and the code is updated where it differs.

## Problem Statement

The marketplace has no accounts. Nobody can sign up, sign in or stay signed in, so no feature can know who is calling: no Cart, Checkout, Shop or Review can belong to anyone, and no route can be limited to a role. Every later feature relies on a signed-in `CurrentUser` and its roles.

Signing in also has to be safe for a public site. Passwords must not be guessable by brute force, a stolen Refresh token must be noticed, and a User must be able to see their Sessions and end the ones they don't recognise. This must work for a browser SPA and a mobile app.

## Solution

A visitor registers with an email, a password and a display name. They become a User with the `BUYER` role and are signed in right away. Later they log in with the same email and password. Each sign-in opens a Session for that device.

A Session is kept alive by a short-lived access token and a Refresh token. The Refresh token is swapped for a new one on every use and lasts 30 days from its last use. If a used Refresh token is presented again, Reuse detection ends its whole Session. A browser keeps the Refresh token in a strict cookie. A mobile app receives it in the response body.

A signed-in User can:
- log out;
- see their active Sessions and revoke any one of them, or every one except the current one;
- change their password, which signs out every other Session.

Repeated wrong passwords trigger a Login lockout. Rate limits slow down guessing and mass registration. A daily job deletes Sessions that are no longer needed.

## User Stories

### Registering
1. As a visitor, I want to register with my email, a password and a display name, so that I have an account on the marketplace.
2. As a visitor, I want to be signed in as soon as I register, so that I don't have to log in straight after signing up.
3. As a new User, I want to start as a Buyer, so that I can shop without any extra step.
4. As a visitor, I want my email matched however I type its case or surrounding spaces, so that `Me@Mail.com ` and `me@mail.com` are the same account.
5. As a visitor, I want dots and plus-tags in my email kept as I typed them, so that the platform doesn't decide for me that two addresses are the same.
6. As a visitor whose email already has an account, I want a clear "email taken" error, so that I know to log in instead.
7. As a visitor, I want any password of 8 to 128 characters accepted, with no composition rules, so that I can use a passphrase or a password manager.
8. As a visitor, I want field-level validation errors for a bad email, password or display name, so that the app can show which field is wrong.
9. As a signed-in User who registers again, I want a second User and Session to be created, with my first Session left as it was, so that the call behaves the same however it is reached.
10. As another module, I want a `UserRegisteredEvent` with the new User's ID, email, display name and registration time, so that I can keep my own copy of the User without calling `identity`.

### Logging in
11. As a User, I want to log in with my email and password, so that I can use my account on another device.
12. As a User who typed a wrong password, I want the same error as for an unknown email, so that nobody can tell which emails have accounts by logging in.
13. As the platform, I want a failed login for an unknown email to take as long as one for a known email, so that timing doesn't reveal which emails exist.
14. As a User, I want each login to open a separate Session, so that each device can be seen and revoked on its own.

### Tokens and delivery
15. As a browser client, I want the Refresh token in an `HttpOnly; Secure; SameSite=Strict` cookie scoped to the refresh path, so that page scripts can't read it.
16. As a browser client, I want the access token in the response body, so that I can keep it in memory and send it as a bearer token.
17. As a mobile client sending `X-Client-Type: mobile`, I want both tokens in the response body and no cookie, so that I can store them in secure device storage.
18. As a client, I want login, register and refresh to return the same token response (`accessToken`, `tokenType`, `expiresIn`, and `refreshToken` for mobile), so that one piece of client code handles all three.
19. As any module, I want the access token to carry the User ID, roles and Session, and no personal data, so that I can authorise a request without a lookup and a leaked token reveals nothing about the person.
20. As an operator, I want signing keys identified by `kid`, so that I can rotate keys without signing everyone out.
21. As a developer running locally, I want a key pair generated when none is configured, so that the app starts without any setup.

### Refreshing
22. As a client, I want to swap my Refresh token for a new access token and a new Refresh token, so that I stay signed in without typing my password.
23. As a User, I want each refresh to give my Session another 30 days, so that a device I use regularly never signs me out.
24. As a User, I want a Session I haven't used for 30 days to expire, so that a forgotten device doesn't stay signed in forever.
25. As a User whose Refresh token was stolen, I want the reuse of an already-used Refresh token to revoke the whole Session, so that the attacker and I are both signed out and the theft is contained.
26. As a client, I want any refresh failure (missing, unknown, expired, revoked or reused token) to answer with one error code and clear the cookie, so that I can simply send the User to the login screen.
27. As a User whose roles changed, I want my next refresh to carry my current roles, so that a new role reaches me within one access-token lifetime.

### Logging out and Sessions
28. As a User, I want to log out, so that this device is signed out and its Refresh token no longer works.
29. As a User, I want to see my active Sessions, each with when it started, when it was last used, its user agent and whether it's the one I'm using, so that I can recognise my devices.
30. As a User, I want expired and revoked Sessions left out of the list, so that I only see devices that can still act as me.
31. As a User, I want to revoke one of my Sessions, so that I can sign out a device I've lost.
32. As a User, I want revoking my current Session to act as logout, so that the app behaves the same whichever button I use.
33. As a User, I want to revoke every Session except the one I'm using, so that I can sign out everywhere else in one step.
34. As a User, I want an unknown Session ID and another User's Session ID to give the same "not found" answer, so that nobody can probe other Users' Sessions.
35. As a User, I want the platform not to store my IP address with my Sessions, so that less personal data is kept about me.

### Changing password
36. As a User, I want to change my password by giving my current one and a new one, so that I can replace a password I think is known.
37. As a User, I want a password change to sign out every other Session while the one I'm using keeps working, so that anyone else using my account is removed and I'm not interrupted.
38. As a User, I want a wrong current password to give a clear error and change nothing, so that I can try again.

### Login lockout
39. As a User, I want my account locked for 15 minutes after 5 wrong passwords in a row, so that nobody can keep guessing my password.
40. As a User, I want a correct password to reset the count of wrong passwords, so that an occasional typo never adds up to a lockout.
41. As a locked-out User, I want to be told how long to wait, so that I know when I can try again.
42. As a locked-out User, I want even the right password to be refused until the lock ends, so that an attacker can't confirm a guess during the lock.
43. As a User, I want wrong current passwords on change password to count toward the lockout, and a locked account to be unable to change its password, so that a stolen access token can't be used to guess my password.
44. As a User, I want my existing Sessions to keep working while my account is locked, so that a lockout someone else triggered doesn't sign me out.
45. As the platform, I want more wrong passwords than the threshold (for example 12 against a threshold of 5) sent at the same moment to still lock the account and leave a consistent failed-attempt count and lock time, so that sending attempts in parallel doesn't get around the lockout.

### Abuse protection
46. As the platform, I want login limited per client IP and per email, so that one address can't try many accounts and many addresses can't hammer one account.
47. As the platform, I want registration limited per client IP, so that one address can't create accounts in bulk.
48. As the platform, I want refresh limited per client IP and per Session, so that a leaked token or a buggy client can't flood the endpoint.
49. As a client that hit a limit, I want a 429 with `Retry-After`, so that I know when to try again.
50. As an operator, I want every limit value to be a configuration property, so that I can tune limits without a code change.

### Housekeeping
51. As an operator, I want a daily job to delete Sessions that expired without being revoked, and Sessions revoked more than 30 days ago, along with their Refresh tokens, so that the tables don't grow forever.
52. As the platform, I want a revoked Session kept for 30 days after revocation, even past its expiry, so that Reuse detection still recognises its old tokens.
53. As an operator running more than one instance, I want the job to run on only one at a time, so that no two instances delete the same rows.

### Priorities and independent tests

Per [specs.md](../../docs/standards/specs.md#user-stories). A row covers the stories it lists; each is checked alone without the lower-priority rows built.

| Stories | Priority | Independent test |
|---|---|---|
| 1–4, 6–8, 11–14 | P1 | `POST` register or login over HTTP, then check the status, the token response and a `/api/v1/me/**` call with the access token. |
| 15–19, 22, 26 | P1 | Register or log in as a browser and as a mobile client (`X-Client-Type`), then check the cookie or body, the token claims, and a refresh. |
| 5, 9, 10, 20, 21, 23–25, 27 | P2 | Refresh with an old, expired or replayed token, or after a role change, and check the response and that the newest token still works or not. |
| 28–38 | P2 | Log out, list, revoke and change password with a valid access token; check the Session list and that other Sessions fail on refresh. |
| 39–45 | P2 | Send 5 wrong passwords, and more than 5 in parallel, and check the lock, the persisted failed-attempt count and locked-until, `Retry-After` wording and that existing Sessions still refresh. |
| 46–50 | P2 | Lower one limit with `@TestPropertySource`, exceed it and check the 429 and `Retry-After`. |
| 51–53 | P3 | Call the cleanup job directly on backdated Session rows and check which rows remain. |

## Non-Functional Requirements

| Area | Requirement | Tested by |
|---|---|---|
| Security | Passwords are stored hashed. Refresh tokens are stored hashed. The access token carries no personal data (story 19). | `identity` IT reading `identity` rows. |
| Security | A wrong password and an unknown email give identical 401 bodies, and take the same time (stories 12, 13). | API test comparing bodies. |
| Security | The Refresh cookie is `HttpOnly; Secure; SameSite=Strict` and scoped to the refresh path (story 15). | API test on `Set-Cookie`. |
| Limits | Login, register and refresh are rate limited. Every value is a configuration property (stories 46–50). | Rate limit ITs. |
| Lockout | 15 minutes after 5 wrong passwords in a row, also under parallel attempts (stories 39, 45). | Lockout IT with parallel requests. |
| Expiry | A Session expires after 30 days unused. A revoked Session is kept 30 days (stories 24, 52). | Cleanup IT with the test clock. |
| Concurrency | Two refreshes with one token never both succeed. Cleanup runs on one instance at a time (story 53). | Parallel-request IT, ShedLock check. |
| Privacy | No IP address is stored with a Session (story 35). | `identity` row assertion. |
| Performance | None set. Login cost is dominated by the password hash. | none |
| Observability | Tokens and passwords never appear in logs. | Review. |

## Implementation Decisions

### Modules
- **`identity`** is born here. It owns Users, roles, Sessions, Refresh tokens, the Login lockout, and every sign-in decision. It publishes `UserRegisteredEvent` in its public API. It contributes the `/api/v1/auth/**` filter chain, and serves the `/api/v1/me/password` and `/api/v1/me/sessions` routes.
- **`platform`** gains three public APIs (ADR-0025), and `identity` depends on it:
  - `AccessToken` mints an access token for a User, their roles and a Session. `platform` holds the signing keys and verifies the tokens, so the token format lives in one place.
  - `RateLimitApi` takes one token from a named limit's bucket for a key (an IP, an email or a Session). It uses Bucket4j, in memory, for a single instance.
  - `SecurityChainApi` sets up an API filter chain and the bearer-token resource server: CORS, headers, size limit, Problem Details and token verification. A module's chain adds only its own URL rules.
- **`shared`** gains `SessionId`. It also gains `CurrentUser.sessionId()`, read from the `sid` claim. A `DomainException` can carry response headers, so a domain failure can set `Retry-After` or clear a cookie without touching the web advice.

### Settled in grilling

| # | Decision | Recorded in |
|---|---|---|
| 1 | The User table is `users`. | [persistence.md](../../docs/standards/persistence.md#tables-and-columns) |
| 2 | Change password belongs to this feature. | this spec |
| 3 | The access JWT carries `sid`, the Session ID. Its claims are `sub`, `roles`, `sid`, `iss`, `iat` and `exp`, with no PII. | [security.md](../../docs/standards/security.md#access-token) |
| 4 | The header `X-Client-Type: mobile` selects mobile delivery. Anything else is a browser. | [security.md](../../docs/standards/security.md#token-delivery) |
| 5 | The endpoints are as listed below. | this spec |
| 6 | Register takes `email`, `password` and `displayName`. A password is 8–128 characters, with no composition rules and no breached-password check. | this spec |
| 7 | A taken email returns 409 `IDENTITY_EMAIL_TAKEN`. Register still signs the User in, so its answer reveals which emails exist. This is accepted, and rate limits keep it in check. | this spec |
| 8 | Emails are trimmed and lowercased on the way in, and uniqueness is on that value. Dots and plus-tags are kept. | this spec |
| 9 | Login lockout is per account: 5 consecutive failures lock it for a fixed 15 minutes, and a success resets the count. Its state is kept on the User. It answers 423 `IDENTITY_LOGIN_LOCKED` with `Retry-After`. An unknown email gets the same 401 as a wrong password, after a dummy hash. | [security.md](../../docs/standards/security.md#abuse-protection) |
| 10 | The auth Bucket4j values are configuration properties. | [security.md](../../docs/standards/security.md#abuse-protection) |
| 11 | A sessions list entry has `id`, `createdAt`, `lastUsedAt`, `userAgent` and `current`. No IP is stored. There is no cap on Sessions per User. | this spec |
| 12 | A Session's lifetime slides: each rotation gives it another 30 days. | [security.md](../../docs/standards/security.md#refresh-token) |
| 13 | There is no grace window on Refresh token reuse. Clients must run one refresh at a time. | [security.md](../../docs/standards/security.md#refresh-token) |
| 14 | The cleanup job runs daily under ShedLock. It deletes, with their Refresh tokens, Sessions that expired without being revoked and Sessions revoked more than 30 days ago. A revoked Session is kept that long, even past its expiry, so Reuse detection still works. | this spec |
| 15 | Register publishes `UserRegisteredEvent(userId, email, displayName, registeredAt)`, with no token in it. There are no `email_verified` or status columns yet: each is born with its own feature. | this spec |
| 16 | The signing keys are a list with one active `kid`. Under `local`, an ephemeral key pair is generated when none is configured. | [security.md](../../docs/standards/security.md#secrets) |
| 17 | Login, register and refresh return `{accessToken, tokenType: "Bearer", expiresIn}`, plus `refreshToken` for mobile only. There is no user object. | this spec |
| 18 | A wrong current password on change password is 422 `IDENTITY_CURRENT_PASSWORD_INCORRECT`, and it counts toward the Login lockout. There is no new Bucket4j limit. | [security.md](../../docs/standards/security.md#abuse-protection) |
| 19 | Revocation isn't checked per request: an access token lives out its 15 minutes. | [security.md](../../docs/standards/security.md#access-token) |
| 20 | Login lockout blocks change password too, not only login. | [security.md](../../docs/standards/security.md#abuse-protection) |
| 21 | Two lockout risks are accepted: anyone can lock out an account they know the email of, and a 423 reveals that the email exists. | [security.md](../../docs/standards/security.md#abuse-protection) |
| 22 | Register ignores any access token the call carries. A signed-in caller gets a second User and Session, and their first Session is untouched. Clients don't offer register while signed in. | this spec |

No ADR is needed beyond ADR-0025: every decision resolves an open item or adds detail to an existing rule, and none reverses one.

### Endpoints

| Method and path | Auth | Success | Notes |
|---|---|---|---|
| `POST /api/v1/auth/register` | public | 201, token response | Grants `BUYER`, opens a Session, publishes `UserRegisteredEvent`. |
| `POST /api/v1/auth/login` | public | 200, token response | Opens a Session. The lockout and rate limits apply. |
| `POST /api/v1/auth/refresh` | Refresh token (cookie, or body for mobile) | 200, token response | Rotates the token and slides the Session's expiry. On any failure it also clears the cookie. |
| `POST /api/v1/auth/logout` | access token | 204 | Revokes the Session in `sid` and clears the cookie. |
| `POST /api/v1/me/password` | access token | 204 | Body: `currentPassword`, `newPassword` (8–128). Revokes every other Session. The current one keeps working, and no new tokens are issued. |
| `GET /api/v1/me/sessions` | access token | 200 | The caller's active Sessions, most recently used first. |
| `DELETE /api/v1/me/sessions/{id}` | access token | 204 | Revokes one of the caller's Sessions. Revoking the current one acts as logout and clears the cookie. |
| `DELETE /api/v1/me/sessions` | access token | 204 | Revokes every Session except the current one. |

Any other path or method under `/api/v1/auth/**` is denied. Field limits: an email is at most 254 characters, a display name is non-blank and at most 100 characters, and a stored user agent is truncated to 512 characters.

### Error codes
They are declared in the `identity` module's enum ([api.md](../../docs/standards/api.md#error-code-catalog)).

| Code | Status | When |
|---|---|---|
| `IDENTITY_EMAIL_TAKEN` | 409 | Register with an email that's already in use, in any casing. |
| `IDENTITY_INVALID_CREDENTIALS` | 401 | A wrong email or password at login. |
| `IDENTITY_LOGIN_LOCKED` | 423 | The Login lockout is active. Comes with `Retry-After`. |
| `IDENTITY_REFRESH_TOKEN_INVALID` | 401 | The Refresh token is missing, unknown, expired, revoked or reused. |
| `IDENTITY_CURRENT_PASSWORD_INCORRECT` | 422 | Change password with the wrong current password. |
| `IDENTITY_SESSION_NOT_FOUND` | 404 | The Session is unknown, already over, or another User's. |

The cross-cutting codes used are `VALIDATION_FAILED`, `AUTHENTICATION_REQUIRED` and `RATE_LIMITED`.

### Schema
All tables are in the one `public` schema (the one-schema ADR), with UUIDv7 keys (ADR-0005).
- `users`: the normalised, unique email; the Argon2id password hash; the display name; the lockout state (consecutive failure count, locked-until); and the audit columns and version.
- `user_roles`: a User's roles, limited to `BUYER`, `SELLER` and `ADMIN`.
- `sessions`: the User, the user agent, last used, expires at, revoked at, and the audit columns. No IP.
- `refresh_tokens`: every token a Session has had, as a SHA-256 of the opaque value, with a used-at time. A used token stays until its Session is deleted, so presenting it again is recognised as reuse. Tokens are deleted along with their Session.
- The lockout columns arrive in their own expand-only migration, with the lockout issue.

### Behaviour that needs care
- **Password hashing runs outside any transaction.** A failure that must survive its own error (a counted failed attempt, or a revocation after reuse) commits in its own transaction before the error is thrown.
- **Concurrency is settled in the database** ([concurrency.md](../../docs/standards/concurrency.md)):
  - A failed attempt is one atomic increment, and locking is a conditional update. Locking also resets the count, so one failure after a lock ends doesn't lock again.
  - A Refresh token is marked used by a conditional update. Of two refreshes with one token, exactly one wins, and the other counts as reuse and revokes the Session.
  - Two registrations with one email are decided by the unique constraint, which maps to `IDENTITY_EMAIL_TAKEN`.
- **Refresh reads the User's current roles**, so a role granted later reaches the next access token.
- **Rate limit keys:**
  - login: client IP, and the normalised email;
  - register: client IP;
  - refresh: client IP, and the Session of the presented token when the token is known.

  The client IP follows the `RemoteIpValve` rule in security.md.

  | Limit | Value |
  |---|---|
  | login per IP | 20 / minute |
  | login per email | 10 / minute |
  | register per IP | 5 / hour |
  | refresh per IP | 60 / minute |
  | refresh per Session | 10 / minute |

  The password reset limits (10 / hour per IP, 3 / hour per email) are configured here too, for step 2 to apply.
- **The cleanup job** claims rows in batches with `FOR UPDATE SKIP LOCKED`, and runs under ShedLock ([concurrency.md](../../docs/standards/concurrency.md#scheduled-jobs)).

### Client requirements
- Run one refresh at a time across tabs, for example with a lock or a BroadcastChannel, because a second refresh with the same token signs the User out.
- Keep the access token in memory. Mobile apps send `X-Client-Type: mobile`.
- Don't offer register while signed in.

## Testing Decisions

### What a good test is here
A test exercises behaviour a client can observe: the HTTP status and Problem Details `code`, the token response, the cookie, the `Retry-After` header, and whether login, refresh or a `/api/v1/me/**` call still works afterwards. Reuse detection, for example, is proven by the newest token failing after an old one was replayed, not by reading `revoked_at`. The database is read directly only for state nothing outside can observe: the stored email form and password hash, the lockout counter, and Session rows (user agent, no IP, times).

### Seams
1. **The HTTP API in the full app.** This is the main seam, and it covers every story but the cleanup job.
   - Tests use the shared `@IntegrationTest` setup with `MockMvc`, on the shared Postgres Testcontainer, with a fixed test `Clock`.
   - An `AuthSupport` helper drives register, login and refresh, and returns the tokens.
   - An `IdentityDb` helper reads or arranges `identity` rows: backdating a Session to test expiry, and reading the lockout counter.
2. **The cleanup job called directly.** Its schedule is not waited on, and a separate check confirms the daily cron and the ShedLock lock.
3. **Unit tests in `platform`** for the token issuer, the key ring and `kid` selection, and the rate limiter. None of these needs a Spring context.

No other seam is needed: the feature touches no external system.

### Conventions
- Full-context tests are `*IT`. Unit tests are `*Test`, with no Spring context or container.
- Tests use `@DisplayName` sentences, `// given / when / then` sections, one behaviour per test, and constructor injection.
- A class Javadoc names the issue it covers.
- Tables are truncated between tests ([testing.md](../../docs/standards/testing.md#infrastructure)). A test still registers its own User with a fresh email, and limit tests use their own client addresses, because buckets live as long as the context.
- The `test` profile sets every limit very high. A test that exercises a limit lowers only that limit with `@TestPropertySource`.
- Concurrency stories (45, and two refreshes with one token) are tested with real parallel requests on a shared start barrier. A threshold test (story 45) sends more requests than the threshold and asserts the persisted state after all have finished (testing.md#required-tests).
- Postgres only. Mockito only at module API boundaries.

### Modules tested and prior art
- **`identity`, through the API.** There is one test class per issue area: register and login, refresh, sessions, change password, lockout, rate limits, and cleanup. Prior art is the `platform` integration tests that drive the app over HTTP, such as `ManagementEndpointsIT` and `ChunkedBodyLimitIT`.
- **`platform`, as units.** Prior art is the `platform` unit tests, such as `RequestSizeLimitFilterTest`.
- The `ModularityTest` architecture test must pass with the new `user → platform` edge.

## Out of Scope

- Email verification and Password reset: step 2, `email-verification-and-reset`. This feature only sets the reset request's rate limit values.
- Account status and admin user management: step 3. There is no status column here, and refresh doesn't check one yet.
- Profile, `GET /api/v1/me` and avatar: step 5.
- Seller registration and how a new role reaches live tokens: step 6, `seller-shop`. The endpoint's path and body are still open (OD-04 in [open-decisions.md](../../docs/standards/open-decisions.md)). How the role reaches live tokens is settled (OD-09): the seller registration response returns new tokens ([security.md](../../docs/standards/security.md#planned)).
- Google sign-in: step 19.
- Rejected, with the decision that records each:
  - checking revocation per request: an access token lives out its 15 minutes (decision 19, [security.md](../../docs/standards/security.md#access-token));
  - a refresh grace window: clients run one refresh at a time (decision 13, [security.md](../../docs/standards/security.md#refresh-token));
  - a cap on Sessions per User: decision 11;
  - breached-password checks: decision 6, a password of 8–128 characters has no other rule;
  - storing IPs with a Session: less personal data kept (story 35, the Privacy requirement).

## Issues

| # | Issue | Blocked by |
|---|---|---|
| 01 | [Platform auth plumbing (prefactor)](issues/01-platform-auth-plumbing.md) | bootstrap |
| 02 | [Register](issues/02-register.md) | 01 |
| 03 | [Login](issues/03-login.md) | 02 |
| 04 | [Refresh with rotation and Reuse detection](issues/04-refresh-rotation-and-reuse.md) | 02 |
| 05 | [Logout and the sessions list](issues/05-logout-and-sessions-list.md) | 02 |
| 06 | [Login lockout](issues/06-login-lockout.md) | 03 |
| 07 | [Change password](issues/07-change-password.md) | 05, 06 |
| 08 | [Auth rate limits with Bucket4j](issues/08-auth-rate-limits.md) | 03, 04 |
| 09 | [Session cleanup job](issues/09-session-cleanup-job.md) | 02 |

Ticket order and priority: tickets 02 and 04 were built with a few P2 stories (5, 9, 10 in ticket 02; 23–25 and 27 in ticket 04) beside their P1 stories, because they share one code path. specs.md#tickets asks for every P1 story to be covered before any P2 story, so this is a recorded deviation of a built feature. It is not re-cut.

Every issue is done when the "Done means" list in `CLAUDE.md` holds. When an issue is picked up, check the existing code against it and update the code where it differs.

## Further Notes

- `UserRegisteredEvent` has no consumer yet. `notification` projects it into its Recipient directory in step 2.
- The `sid` claim is what logout, change password and the sessions list's `current` flag rely on, because the refresh cookie is scoped to the refresh path and never reaches those endpoints.
- The lockout state lives on the User and not in Bucket4j, because it must survive a restart and be cleared by a Password reset in step 2.
