# 02: Register

**What to build:** A visitor registers with an email, a password and a display name. They become a User with the `BUYER` role, and are signed in straight away in a new Session. The `user` module is born here, along with its schema and the `/api/v1/auth/**` filter chain.

**Blocked by:** 01 (Platform auth plumbing)

**Status:** ready-for-agent

Spec: [Accounts and auth](../spec.md), stories 1–10 and 15–18, decisions 1, 3–8, 15, 17 and 22.

- [ ] The `user` module exists, depends on `shared` and `platform`, and passes the modularity test.
- [ ] Its first migration creates schema `identity`:
  - `users`: email, Argon2id password hash, display name, audit columns and version;
  - `user_role`: limited to `BUYER`, `SELLER` and `ADMIN`;
  - `session`: user agent, last used, expires at, revoked at, and no IP;
  - `refresh_token`: a SHA-256 of the token, and a used-at time. Tokens are deleted with their Session.
- [ ] `user` contributes the `/api/v1/auth/**` chain on top of `ApiSecurity`. Paths and methods it doesn't serve are denied.
- [ ] `POST /api/v1/auth/register`:
  - validates the fields: `email` must be a valid address of at most 254 characters, `password` 8–128 characters, and `displayName` non-blank and at most 100 characters. A failure answers `VALIDATION_FAILED` with field errors.
  - normalises the email by trimming it and lowercasing it, and keeps dots and plus-tags;
  - hashes the password with Argon2id, outside any transaction;
  - grants `BUYER`, opens a Session with the user agent truncated to 512 characters, and returns 201 with `{accessToken, tokenType: "Bearer", expiresIn}`;
  - publishes `UserRegisteredEvent(userId, email, displayName, registeredAt)` in `user`'s public API, with no token in it.
- [ ] Delivery follows `X-Client-Type`:
  - a browser gets the Refresh token only in an `HttpOnly; Secure; SameSite=Strict` cookie scoped to `/api/v1/auth/refresh`;
  - `mobile` gets `refreshToken` in the body and no cookie.
- [ ] A taken email, in any casing, returns 409 `USER_EMAIL_TAKEN`. When two registrations with one email race, the unique constraint decides, and the loser also gets 409.
- [ ] Register ignores any access token the call carries. A signed-in caller gets a second User and Session, and their first Session is untouched (decision 22).
- [ ] `USER_EMAIL_TAKEN` is declared in `user`'s error code enum, and the committed OpenAPI spec is regenerated.
- [ ] Tests, through the HTTP API:
  - both delivery modes;
  - the stored email form, the `BUYER` role and the Argon2id hash;
  - the event is published with the right fields and no token;
  - a duplicate email, also with different casing;
  - validation;
  - other `/auth` paths and methods are denied;
  - a signed-in caller who registers gets a second User, and their first Session still works.
