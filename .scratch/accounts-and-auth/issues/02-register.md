# 02: Register

**What to build:** A visitor registers with an email, a password and a display name. They become a User with the `BUYER` role, and are signed in straight away in a new Session. The `identity` module is born here, along with its tables and the `/api/v1/auth/**` filter chain.

**Blocked by:** 01 (Platform auth plumbing)

**Status:** done

Spec: [Accounts and auth](../spec.md), stories 1–10 and 15–18, decisions 1, 3–8, 15, 17 and 22.

- [x] The `identity` module exists, depends on `shared` and `platform`, and passes the modularity test.
- [x] Its first migration creates the identity tables:
  - `users`: email, Argon2id password hash, display name, audit columns and version;
  - `user_roles`: limited to `BUYER`, `SELLER` and `ADMIN`;
  - `sessions`: user agent, last used, expires at, revoked at, and no IP;
  - `refresh_tokens`: a SHA-256 of the token, and a used-at time. Tokens are deleted with their Session.
- [x] `identity` contributes the `/api/v1/auth/**` chain on top of `SecurityChainApi`. Paths and methods it doesn't serve are denied.
- [x] `POST /api/v1/auth/register`:
  - validates the fields: `email` must be a valid address of at most 254 characters, `password` 8–128 characters, and `displayName` non-blank and at most 100 characters. A failure answers `VALIDATION_FAILED` with field errors.
  - normalises the email by trimming it and lowercasing it, and keeps dots and plus-tags;
  - hashes the password with Argon2id, outside any transaction;
  - grants `BUYER`, opens a Session with the user agent truncated to 512 characters, and returns 201 with `{accessToken, tokenType: "Bearer", expiresIn}`;
  - publishes `UserRegisteredEvent(userId, email, displayName, registeredAt)` in `identity`'s public API, with no token in it.
- [x] Delivery follows `X-Client-Type`:
  - a browser gets the Refresh token only in an `HttpOnly; Secure; SameSite=Strict` cookie scoped to `/api/v1/auth/refresh`;
  - `mobile` gets `refreshToken` in the body and no cookie.
- [x] A taken email, in any casing, returns 409 `IDENTITY_EMAIL_TAKEN`. When two registrations with one email race, the unique constraint decides, and the loser also gets 409.
- [x] Register ignores any access token the call carries. A signed-in caller gets a second User and Session, and their first Session is untouched (decision 22).
- [x] `IDENTITY_EMAIL_TAKEN` is declared in `identity`'s error code enum, and the committed OpenAPI spec is regenerated.
- [x] Tests, through the HTTP API:
  - both delivery modes;
  - the stored email form, the `BUYER` role and the Argon2id hash;
  - the event is published with the right fields and no token;
  - a duplicate email, also with different casing;
  - validation;
  - other `/auth` paths and methods are denied;
  - a signed-in caller who registers gets a second User, and their first Session still works.

## Requirements → tests

| Requirement | Test |
|---|---|
| Stories 1–4, 6–8 (register, delivery modes, stored form, validation) | `RegisterAndLoginIT.registerAsBrowser`, `.registerAsMobile`, `.registerStoresTheAccount`, `.duplicateEmail`, `.registerValidation`, `.registerFieldLimits` |
| Story 5 (dots and plus-tags kept) | `RegisterAndLoginIT.dotsAndPlusTagsAreKept` |
| Story 9 (second User and Session) | `RegisterAndLoginIT.registerWhileSignedIn` |
| Story 10 (`UserRegisteredEvent`) | `RegisterAndLoginIT.registerPublishesTheEvent` |
| Stories 15–18 (delivery, no IP, user agent truncated) | `RegisterAndLoginIT.sessionStoresNoIp`, `.userAgentIsTruncated`, `.otherAuthPathsAreDenied`, `.otherMethodsAreDenied` |
| NFR Security: Argon2id hash | `RegisterAndLoginIT.registerStoresTheAccount` |

**Contended writes:** 

- **Two registrations of one email.** The unique constraint decides: `RegisterAndLoginIT.racingRegistrations`.
