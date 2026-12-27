# 08: Slot rate limit and the PENDING cap

**What to build:** no User can fill the bucket. Slot requests are rate-limited per User, and a User with too many unfinished uploads must Confirm or wait for them to be discarded before requesting more. Covers story 14 (P2).

**Blocked by:** 02

**Status:** ready-for-agent

Spec: [Media upload](../spec.md) (Slot request; NFR Limits), [security.md](../../../docs/standards/security.md#abuse-protection)

- [x] Bucket4j limits slot requests to 30 per User per hour (configurable), with no per-IP limit. A hit returns 429 `RATE_LIMITED` with `Retry-After`. Reuse the existing `platform` rate-limit plumbing.
- [ ] A slot request when the caller already has 20 `PENDING` Images (configurable) returns 409 `MEDIA_TOO_MANY_PENDING`. This is a soft cap: no lock, and no concurrency test, by decision.
- [x] `MEDIA_TOO_MANY_PENDING` is added to `MediaErrorCode` (created by whichever ticket adds the first code, with the convention test and the OpenAPI `code` enum covering it), and the OpenAPI spec is regenerated.
- [x] Tests (HTTP seam):
  - the 20th `PENDING` slot succeeds and the 21st returns 409;
  - the 31st slot request within an hour returns 429 with `Retry-After`, and another User is unaffected.
  (Set the rate limit high in the cap test, or the cap low in the rate-limit test, so the two don't interfere.)

## Requirements → tests

| Requirement | Test |
|---|---|
| Rate limit of 30 per hour | `SlotRateLimitIT.rateLimit` |
| PENDING cap of 20 | `PendingCapIT.cap` |

**Contended writes:** 

- **Slot requests racing the PENDING cap.** The spec waives the race test by decision. That waiver against security.md#uploads and testing.md#required-tests is **unresolved** (standards review S10 / SPEC-08). No race test exists, and none is added here.

**Review note (2026-12-05):** Open decision, standards review S10 / SPEC-08: the soft PENDING cap against a hard cap and the required race test. The second checkbox (the soft cap, no race test) stays unticked until it is decided.
