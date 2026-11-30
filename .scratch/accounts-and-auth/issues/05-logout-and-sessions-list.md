# 05: Logout and the sessions list

**What to build:** A signed-in User can log out, see their active Sessions, and revoke one Session or every Session except the current one.

**Blocked by:** 02 (Register)

**Status:** ready-for-agent

Spec: [Accounts and auth](../spec.md), stories 28–35, decisions 11 and 19.

- [ ] `POST /api/v1/auth/logout` needs an access token. It revokes the Session in `sid`, clears the refresh cookie and returns 204. Logging out a Session that is already revoked changes nothing.
- [ ] `GET /api/v1/me/sessions` lists the caller's active Sessions, most recently used first. Each entry has `id`, `createdAt`, `lastUsedAt`, `userAgent` and `current`, where `current` is true for the Session in `sid`. Expired and revoked Sessions are left out.
- [ ] `DELETE /api/v1/me/sessions/{id}` revokes one of the caller's active Sessions and returns 204. Revoking the current one acts as logout and clears the cookie. An unknown Session, one that is already over, and another User's Session all return 404 `USER_SESSION_NOT_FOUND`, and nothing is changed.
- [ ] `DELETE /api/v1/me/sessions` revokes every Session except the current one and returns 204.
- [ ] A revoked Session's Refresh token then fails with `USER_REFRESH_TOKEN_INVALID`. Its access token keeps working until it expires, by design (decision 19).
- [ ] `USER_SESSION_NOT_FOUND` is declared, and the OpenAPI spec is regenerated.
- [ ] Tests, through the HTTP API:
  - the list's fields and the `current` flag;
  - an expired Session is not listed;
  - logout revokes only the current Session and clears the cookie;
  - logout needs an access token;
  - revoking another Session, and revoking the current one;
  - an ownership negative test: User A gets 404 for User B's Session, and B's Session is untouched;
  - "revoke the others" keeps the current Session.
