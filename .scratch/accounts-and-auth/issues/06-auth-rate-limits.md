# Auth rate limits with Bucket4j

Status: ready-for-agent
Blocked by: 01
Spec: [Accounts and auth](../spec.md)

## What

Bucket4j is born in `platform`, as an in-memory, single-instance rate limiter that any module can apply. This issue applies it to the auth endpoints with the values in [security.md](../../../docs/standards/security.md#abuse-protection).

## Acceptance criteria

- [ ] `platform` provides the rate-limiting building block, keyed by client IP and by an account key (an email or a Session). Limits are configuration properties.
- [ ] The values are applied as configured:

  | Endpoint | Per IP | Per account |
  |---|---|---|
  | login | 20 / min | 10 / min per normalised email |
  | register | 5 / hour | — |
  | refresh | 60 / min | 10 / min per Session |

- [ ] The password reset request values (10 / hour per IP, 3 / hour per email) are in configuration now. Step 2 applies them when it builds the endpoint.
- [ ] A hit returns 429 `RATE_LIMITED` with `Retry-After`.
- [ ] Client IP resolution is documented. Behind Caddy, it trusts the forwarded header only from the proxy.
- [ ] Tests:
  - an API test per endpoint showing the limit trips and the response shape;
  - a test that the limits come from configuration.
