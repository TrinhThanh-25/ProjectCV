# Refresh with rotation and reuse detection

Status: ready-for-agent
Blocked by: 01
Spec: [Accounts and auth](../spec.md)

## What

A client swaps its refresh token for a new access token and a new refresh token. Reusing an old refresh token revokes the whole Session.

## Acceptance criteria

- [ ] `POST /api/v1/auth/refresh` reads the token from the cookie, or from the body when `X-Client-Type: mobile`.
- [ ] Every use rotates the token: the old one is marked used, a new one is stored hashed, the Session's expiry slides to 30 days from now, and `lastUsedAt` is updated.
- [ ] Presenting a used token revokes the Session. There's no grace window, so two concurrent refreshes with one token revoke it too.
- [ ] A missing, unknown, expired, revoked or reused token returns 401 `USER_REFRESH_TOKEN_INVALID` and clears the cookie.
- [ ] The new access token keeps the same `sid`.
- [ ] Tests:
  - rotation;
  - reuse revokes the Session, and its newest token then fails too;
  - expiry after 30 days idle, using a fixed clock;
  - sliding expiry;
  - both delivery modes.
