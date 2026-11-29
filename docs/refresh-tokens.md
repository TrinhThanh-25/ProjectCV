# Refresh tokens

## Approved ProjectCV behavior

- Register (201), local login (204) and Google login issue both credentials as HttpOnly cookies. Existing response bodies and Google redirect behavior stay unchanged.
- Access JWT: default 15 minutes, existing HS256 signing key, issuer and claims (`sub=username`, `userId`, roles/permissions). No audience or JWT revocation requirement is added.
- Refresh token: 32 cryptographically random bytes, Base64 URL encoded without padding. Only its SHA-256 hash is stored in PostgreSQL.
- Each successful refresh consumes the presented token and issues a new token expiring in seven days, bounded by the original session's absolute 30-day expiry.
- Reusing a consumed token revokes its refresh session, including the successor. Other sessions remain usable. This also applies to consumed tokens whose individual expiry has passed, while their session is still active.
- Logout revokes the refresh session identified by the refresh cookie and expires both cookies. Missing, malformed or unknown logout credentials are idempotent. Duplicate refresh cookies are rejected.
- Access JWTs remain usable until expiry after logout/reuse. Existing live account/authority checks remain enabled. Password changes preserve refresh sessions, as explicitly requested.

## Idempotency planning scope - 2026-11-23

Login, registration and refresh Idempotency Key support are deferred. Media routes are also excluded from the current generic engine by explicit approval. Existing login/registration behavior, refresh-session creation, rotation and reuse detection remain unchanged. Generic keys for `PUT /api/auth/password` remain approved for a future implementation phase with sensitive-request fingerprint protections and no plaintext passwords or recoverable credentials. See the [consolidated architecture report](idempotency-plan.md) and the single future-work entry per deferred endpoint in [TODOlist.md](../TODOlist.md). This is a documentation decision, not an implemented feature.

## HTTP usage

1. Obtain the production CSRF cookie/token from `GET /api/csrf`.
2. Send the CSRF header with register/login and other unsafe requests; browsers must include cookies.
3. Call `POST /api/auth/refresh` with the `refresh_token` cookie and CSRF header. Success returns 204, an empty body and both replacement cookies. No access JWT is required; an expired or invalid access cookie is ignored on this endpoint.
4. Refresh failures return 401 `ApiError` and clear both cookies. Missing/invalid CSRF is rejected by the security filter with 403 before refresh processing.
5. Call `POST /api/auth/logout` with CSRF and the refresh cookie to revoke that refresh session.

### Managing other sessions

All session-management endpoints require a valid `access_token` cookie and operate only on sessions belonging to the authenticated user's JWT `userId`. Mutations additionally require CSRF and return 204 with no body. Listing is a GET returning 200 and does not require a CSRF header.

| Endpoint | Behavior |
|---|---|
| `GET /api/auth/sessions` | Returns a paginated list of active owned sessions with `id`, `createdAt`, `expiresAt`, and `current`. Requires a valid access cookie and a current unused refresh cookie belonging to the same user. |
| `POST /api/auth/logout-others` | Also requires the current `refresh_token` cookie. Preserves its session and revokes all other unexpired, unrevoked sessions for the user. |
| `DELETE /api/auth/sessions/{sessionId}` | Revokes the user's session identified by a UUID. Repeating a request for an already revoked owned session succeeds. Unknown and other users' session IDs both return 404. |

Logout-others rejects missing, malformed, unknown, consumed, expired, revoked, or other users' refresh credentials with 401 and makes no session changes. It does not rotate or consume the current token. Session locks are acquired in UUID order before validating the current token and revoking other sessions, avoiding inconsistent lock ordering between concurrent logout-others requests. Sessions created after the query's snapshot are outside that request's scope.

Targeted logout can revoke the current session as well. These management endpoints do not modify browser cookies; use the existing `POST /api/auth/logout` for current-browser cookie clearing. As with ordinary logout, issued access JWTs remain usable until expiry subject to live account checks. Use UUIDs from `GET /api/auth/sessions` for targeted logout. Listing defaults to page 0, size 20 (maximum 100), sorted by `createdAt,desc` with an ID tie-breaker. Allowed sort fields are `id`, `createdAt`, and `expiresAt`. Revoked and expired sessions are excluded. Missing, malformed, consumed, expired, revoked, or foreign refresh credentials return 401 without rotating tokens or clearing cookies. The response uses `Cache-Control: no-store` and never contains raw credentials or hashes. Device/IP/user-agent metadata is not stored.

The access cookie uses path `/`; the refresh cookie uses `/api/auth`. Both inherit the existing Secure and SameSite settings. Token responses prevent caching. Raw tokens must not be logged. Clients must coordinate refresh requests: there is no grace window, so presenting the same token twice revokes the session, including after a lost response/retry.

## Persistence and transaction boundaries

Migration `V6__refresh_sessions_and_tokens.sql` adds sessions, hashed tokens, foreign keys, checks and indexes. User deletion cascades sessions, and session deletion cascades token history. Existing migrations are unchanged.

Refresh first resolves a scalar session ID and acquires a repository `PESSIMISTIC_WRITE` lock on that session, then reads mutable token state. Rotation and token issuance occur in one transaction. Unexpected database/signing failures roll back consumption. `InvalidRefreshTokenException` is explicitly excluded from rollback so reuse/account-status revocation is committed before returning 401; the `AuthService.refresh` delegator does not wrap this transaction.

Cleanup runs hourly by default. It removes sessions only after their absolute expiry plus retention, cascading their tokens. Consumed history is deliberately retained until then so reuse detection is not silently lost when an individual token expires. Revoked sessions follow the same retention policy. Cleanup does not log tokens.

## Optional environment overrides

| Variable | Default |
|---|---|
| `JWT_ACCESS_TOKEN_EXPIRATION_SECONDS` | `900` |
| `JWT_REFRESH_TOKEN_TTL` | `7d` |
| `JWT_REFRESH_SESSION_TTL` | `30d` |
| `JWT_REFRESH_CLEANUP_RETENTION` | `1d` after absolute session expiry |
| `JWT_REFRESH_CLEANUP_ENABLED` | `true` |
| `JWT_REFRESH_CLEANUP_CRON` | `0 0 * * * *` |

Existing JWT secret/issuer and cookie environment variables remain in use. An externally configured access TTL overrides the new default: change an existing `JWT_ACCESS_TOKEN_EXPIRATION_SECONDS=3600` to `900` when the approved 15-minute policy is desired. No new secret is required. Both Compose files forward the optional refresh overrides with the defaults above.

The existing development Compose deliberately disables Flyway to protect crawler data. That database must receive V6 through a separately authorized migration before running this version with `ddl-auto=validate`. This task does not migrate that database or enable Flyway there.

## Verification scope

Unit, MVC and sequential PostgreSQL/API integration tests cover issuance, rotation, cookie attributes, CSRF, reuse revocation committed on failure, logout, account status, password-change semantics, database rollback and cleanup history/cascade. Databases used for integration tests are disposable Testcontainers; no local/dev/prod migration is executed by this work.

Concurrency tests and immediate access JWT revocation remain deferred. The lock implementation is not presented as proof that concurrent behavior has been tested.


## Session listing verification — 2026-11-21

Selected verification passed: 67 unit and 64 PostgreSQL integration/API cases,
including all 18 `RefreshTokenControllerIT` cases. Listing checks cover ownership,
current flag, pagination, revoked/expired filtering, absent credentials, foreign
refresh credentials, consumed tokens, sort validation and credential-free DTOs.
The existing full-suite test-compilation blocker in seven unrelated test files
remains; verification used a temporary POM excluding those files without changing
the production POM. No live database was migrated.
