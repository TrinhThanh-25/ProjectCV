# Register and login

Status: ready-for-agent
Blocked by: bootstrap
Spec: [Accounts and auth](../spec.md)

## What

The `user` module is born. A visitor can register with email, password and display name, and can log in, getting a Session and tokens either way.

## Acceptance criteria

- [ ] The `user` module exists with its first migration: schema `identity`, table `identity.users` (email normalised and unique, Argon2id password hash, display name, roles), and the Session and refresh-token tables.
- [ ] The `/api/v1/auth/**` filter chain lives in `user`. The main chain and `CurrentUser` stay in `platform`.
- [ ] `POST /api/v1/auth/register`: validates `email`, `password` (8–128) and `displayName`; normalises the email (trim and lowercase); grants `BUYER`; opens a Session; returns 201 with the token response; publishes `UserRegisteredEvent(userId, email, displayName, registeredAt)`. A taken email returns 409 `USER_EMAIL_TAKEN`.
- [ ] `POST /api/v1/auth/login`: the right credentials open a Session and return 200 with the token response. A wrong password and an unknown email both return 401 `USER_INVALID_CREDENTIALS`, the unknown email after a dummy hash.
- [ ] The access JWT is RS256 with `kid`, lasts 15 minutes, and has claims `sub`, `roles`, `sid`, `iss`, `iat` and `exp`, with no PII.
- [ ] Signing keys are a configured list with one active `kid`. Under `local`, an ephemeral key pair is generated when none is configured.
- [ ] Token delivery follows `X-Client-Type`: browsers get the refresh cookie (`HttpOnly; Secure; SameSite=Strict`, path `/api/v1/auth/refresh`) and no `refreshToken` in the body. Mobile clients get `refreshToken` in the body and no cookie.
- [ ] Each Session stores its `userAgent`, `createdAt` and `lastUsedAt`, and no IP.
- [ ] The `user` error code enum declares `USER_EMAIL_TAKEN` and `USER_INVALID_CREDENTIALS`, and the committed OpenAPI spec is regenerated.
- [ ] Tests:
  - API tests for both delivery modes;
  - a test that the event is published;
  - the duplicate email case, including different casing;
  - a test that a JWT from login is accepted on a `/api/v1/me/**` route.
