# 08: Auth rate limits with Bucket4j

**What to build:** Login, register and refresh are rate-limited per client IP and per account, so nobody can guess passwords at speed, mass-register or flood refresh. A client that hits a limit is told when to retry. Bucket4j is born in `platform` as a building block any module can use.

**Blocked by:** 03 (Login), 04 (Refresh with rotation and Reuse detection)

**Status:** done

Spec: [Accounts and auth](../spec.md), stories 46–50, decision 10. Values: [security.md](../../../docs/standards/security.md#abuse-protection).

- [x] `platform` exposes `RateLimitApi` in its public API. It takes one token from a named limit's bucket for a key. It uses Bucket4j, in memory, for a single instance. The limits and their sizes are configuration properties.
- [x] A hit returns 429 `RATE_LIMITED` with `Retry-After`.
- [x] The limits applied:

  | Endpoint | Per IP | Per account |
  |---|---|---|
  | login | 20 / minute | 10 / minute per normalised email |
  | register | 5 / hour | — |
  | refresh | 60 / minute | 10 / minute per Session of the presented token, when the token is known |

- [x] The password reset request values (10 / hour per IP, 3 / hour per email) are in configuration now. Step 2 applies them.
- [x] The client IP follows the `RemoteIpValve` rule in security.md: the forwarded header is trusted only from an internal proxy.
- [x] The `test` profile sets every limit very high.
- [x] Tests:
  - an API test per limit showing it trips and the response shape. Each test lowers only its own limit and uses its own client addresses;
  - the per-email login limit holds across several addresses, and the per-Session refresh limit holds whatever the address;
  - the limits bind from configuration;
  - a unit test of the limiter.

## Requirements → tests

| Requirement | Test |
|---|---|
| Stories 46–50 (login, register, refresh limits) | `AuthRateLimitIT.loginPerIp`, `.loginPerAccount`, `.registerPerIp`, `.refreshPerIp`, `.refreshPerSession` |
| Limits bind from configuration | `AuthRateLimitTest.isConfigured`, `RateLimitPropertiesBindingTest` |
| Limiter unit test | `Bucket4jRateLimiterTest` |

**Contended writes:** none. Buckets are in memory in `platform`, not a database write.
