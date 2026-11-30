# 04: Rate limit and Google key outage

**What to build:** Google sign-in can't be used to create Users in bulk from one IP. When Google's signing keys can't be fetched, clients get a clear "try again later" answer, and password login keeps working.

**Blocked by:** 01 (Google sign-in for new and returning Users)

**Status:** ready-for-agent

Spec: [Google sign-in](../spec.md), stories 15 and 26, decision 13.

- [ ] Google sign-in takes a token from a per-IP limit through `RateLimitApi`, keyed by client IP as at login. The default is 20 / minute, set by a configuration property. Over the limit is 429 `RATE_LIMITED` with `Retry-After`.
- [ ] The rate limit is checked before the ID token, so rejected tokens still use up the limit.
- [ ] When Google's keys can't be fetched and none are cached for the token's `kid`, the answer is 503 `USER_GOOGLE_UNAVAILABLE`, and no User or Session is created.
- [ ] `USER_GOOGLE_UNAVAILABLE` is declared, and the OpenAPI spec is regenerated.
- [ ] Tests, through the HTTP API:
  - past the limit, the next call gets 429 with `Retry-After`, including when the earlier calls had bad tokens;
  - with a failing key source swapped in, Google sign-in gets 503 and password login still succeeds.
