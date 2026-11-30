# Logout and the sessions list

Status: ready-for-agent
Blocked by: 01
Spec: [Accounts and auth](../spec.md)

## What

A signed-in User can log out, see their Sessions, and revoke one Session or all the others.

## Acceptance criteria

- [ ] `POST /api/v1/auth/logout` needs an access token. It revokes the Session in `sid`, clears the refresh cookie and returns 204.
- [ ] `GET /api/v1/me/sessions` lists the caller's active Sessions as `id`, `createdAt`, `lastUsedAt`, `userAgent` and `current`, where `current` is true for the Session matching `sid`.
- [ ] `DELETE /api/v1/me/sessions/{id}` revokes that Session and returns 204. If it's the current one, it acts as logout and clears the cookie. A Session that's unknown or another User's returns 404 `USER_SESSION_NOT_FOUND`.
- [ ] `DELETE /api/v1/me/sessions` revokes every Session except the current one and returns 204.
- [ ] A revoked Session's refresh token then fails with `USER_REFRESH_TOKEN_INVALID`. Its access token keeps working until it expires, by design.
- [ ] `USER_SESSION_NOT_FOUND` is declared, and the OpenAPI spec is regenerated.
- [ ] Tests:
  - an ownership negative test: User A can't revoke or see User B's Session (404);
  - logout revokes only the current Session;
  - "revoke others" keeps the current one.
