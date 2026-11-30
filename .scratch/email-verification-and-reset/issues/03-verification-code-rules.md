# 03: Rules for the Verification code

**What to build:** a User can ask for a new Verification code. Only the newest code works, a code dies after 5 minutes or 5 wrong tries, and the already-verified cases are friendly. Sending codes is rate limited.

**Blocked by:** 02 (Register sends a Verification code, and the User verifies it).

**Status:** ready-for-agent

Spec: [Email verification and password reset](../spec.md)

- [ ] `POST /api/v1/me/email-verification/code` returns 202 `{expiresAt}`, replaces any earlier code and sends a new email.
- [ ] Requesting a code while already verified returns 409 `USER_EMAIL_ALREADY_VERIFIED`. Verifying while already verified returns 204.
- [ ] 422 `USER_VERIFICATION_CODE_EXPIRED` covers a code that is expired, replaced, burned or was never sent.
- [ ] The 5th wrong attempt burns the code.
- [ ] New limits, as configuration properties:
  - send code 1/minute and 5/hour per User, and 20/hour per IP;
  - the send at register counts toward the per-User limits;
  - a hit returns 429 `RATE_LIMITED` with `Retry-After`;
  - the `test` profile gets high values.
- [ ] The OpenAPI spec is regenerated.
- [ ] Tests:
  - after moving the clock past 5 minutes, the code is expired;
  - after a new request, the old code is expired and the new one works;
  - 5 wrong tries, then the right code, is expired;
  - the 409 and the idempotent 204;
  - with a lowered limit (`@TestPropertySource`), a code request right after register is 429, and so is the request over the hourly limit.
