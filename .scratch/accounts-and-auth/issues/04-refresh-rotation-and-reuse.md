# 04: Refresh with rotation and Reuse detection

**What to build:** A client swaps its Refresh token for a new access token and a new Refresh token, which keeps its Session alive for another 30 days. If a used Refresh token is presented again, Reuse detection revokes the whole Session.

**Blocked by:** 02 (Register)

**Status:** ready-for-agent

Spec: [Accounts and auth](../spec.md), stories 22–27, decisions 12, 13 and 17.

- [ ] `POST /api/v1/auth/refresh` reads the Refresh token from the cookie, or from the body when `X-Client-Type: mobile`.
- [ ] A valid token is marked used, and a new one is stored as its SHA-256. The Session's expiry moves to 30 days from now and `lastUsedAt` is updated. The response is 200 with the token response, using the same delivery modes as register.
- [ ] The new access token keeps the same `sid` and carries the User's current roles, read at refresh time.
- [ ] A token that was already used revokes its Session, and that revocation is committed even though the call fails. There is no grace window: when two refreshes with one token race, exactly one wins, and the other counts as reuse.
- [ ] A missing, unknown, expired, revoked or reused token returns 401 `USER_REFRESH_TOKEN_INVALID`, and the response clears the cookie.
- [ ] A Session idle for 30 days has expired, and its token no longer refreshes.
- [ ] `USER_REFRESH_TOKEN_INVALID` is declared, and the OpenAPI spec is regenerated.
- [ ] Tests, through the HTTP API with a fixed clock:
  - a refresh in each delivery mode;
  - the old token is dead after rotation;
  - reuse revokes the Session, so its newest token fails too;
  - every failure clears the cookie;
  - expiry after 30 days idle;
  - each rotation slides the expiry;
  - two parallel refreshes with one token.
