# 03: Login

**What to build:** A registered User logs in with their email and password on any device, and gets a new Session and tokens. A wrong password and an unknown email look the same from outside.

**Blocked by:** 02 (Register)

**Status:** ready-for-agent

Spec: [Accounts and auth](../spec.md), stories 11–14 and 19, decisions 8 and 17.

- [ ] `POST /api/v1/auth/login` takes `email` and `password`, and normalises the email in the same way as register.
- [ ] The right credentials open a new Session and return 200 with the token response, using the same delivery modes as register. Each login is a separate Session.
- [ ] A wrong password and an unknown email both return 401 `USER_INVALID_CREDENTIALS`. For an unknown email the password is checked against a dummy hash, so both cases take about as long.
- [ ] The Session stores the user agent, `createdAt` and `lastUsedAt`, and no IP.
- [ ] The access token from login is accepted on a `/api/v1/me/**` route, and `CurrentUser` sees the User, their roles and the Session.
- [ ] `USER_INVALID_CREDENTIALS` is declared, and the OpenAPI spec is regenerated.
- [ ] Tests, through the HTTP API:
  - login with the email in another casing;
  - a wrong password and an unknown email give the same 401;
  - two logins make two Sessions;
  - the Session's stored fields;
  - the token is accepted on a `/api/v1/me/**` route.
