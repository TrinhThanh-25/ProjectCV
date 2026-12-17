# ADR (draft): Endpoints that issue credentials never replay an idempotent response

- Status: Accepted
- Date: 2026-12-15
- Amends: concurrency.md#idempotent-requests (no earlier ADR).

## Context
An idempotency key lets a client retry a request and get the first response back instead of a second effect. Login is the obvious candidate for better UX: a retried login could return the first Session's tokens instead of opening another Session. Replaying a response means storing it, and a login response holds a live access token and refresh token. The rule is that confidential data is never stored in plain form, and refresh tokens are stored only as `token_hash`.

## Decision
- An endpoint whose response holds a credential or a secret (a token, a Reset link, a Verification code) never uses the idempotency store. Today that is register, login, refresh and Google sign-in.
- The two Password reset endpoints (`/api/v1/auth/password-reset/request` and `/api/v1/auth/password-reset`) and the two Email verification endpoints (`/api/v1/me/email-verification` and `.../code`) take an optional `Idempotency-Key` and replay. Their responses hold no secret: 202 or 204 with no body, or the expiry of a code. The stored result is that and nothing else (never the code or the link), so a retry of a lost response repeats no email, no counted guess and no reset.
- A key is scoped by the operation, and by the User when there is one. The anonymous Password reset endpoints have no User, so their scope is the operation alone. The same key on another operation is another request.
- A retried login, Google sign-in or registration simply runs again. A duplicate login leaves one extra Session, which expires by itself and which the User can revoke from the sessions list.
- The idempotency store's stored `response` holds only what the business tables already hold.

## Rejected alternatives
- **Replay login from a stored response:** stores live tokens in plain form. Login has no `user_id` before it succeeds, so `request_hash` would be a fast, offline-crackable hash of the email and password. A replayed refresh token may already have been rotated, so using it would trigger Reuse detection and end the Session: the retry would log the User out.
- **Replay login with the stored response encrypted:** removes the plaintext but keeps the rotated-token problem, and adds key management for a duplicate Session that costs nothing.
- **Scope keys to the Session (`user_id`, `sid`, `key`):** a client that must sign in again before retrying gets a new `sid`, so a retried checkout would create a second order, the exact case the key protects. Random UUID keys do not collide across devices anyway.

## Consequences
- concurrency.md states the rule under Duplicate delivery and keeps the store's mechanics under Planned until checkout builds it.
- A future endpoint that returns a secret is excluded by the rule without a list change.
