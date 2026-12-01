# 09: Email change counts toward the send limits

**What to build:** starting an Email change sends a Verification code, so it counts toward the existing Verification code send limits. Nobody can use it to spam an address, or to get around the limits on Email verification codes. Covers story 22 (P2).

**Blocked by:** 03

**Status:** ready-for-agent

Spec: [Profile and avatar](../spec.md) (Non-Functional Requirements → Limits)

- [ ] The start checks the existing named limits before anything else: 20 per hour per IP, plus 1 per minute and 5 per hour per User. The buckets are shared with Email verification sends.
- [ ] No new named limit and no new property.
- [ ] Exceeding a limit returns 429 `RATE_LIMITED` with `Retry-After`. Nothing is stored and no code is sent.
- [ ] Tests (HTTP seam, lowering only the limit under test with `@TestPropertySource`, each with its own client address):
  - a second start within a minute returns 429;
  - a Verification code request right after a start returns 429, and so does the reverse;
  - the IP limit returns 429 across two Users from the same client address.
