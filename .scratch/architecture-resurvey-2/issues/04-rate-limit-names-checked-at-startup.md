# 04: Rate-limit names checked at startup

**What to build:** the application refuses to start when a rate-limit name a caller uses is not configured, and the binding test covers every name in use.

**Blocked by:** none

**Status:** ready-for-agent

Spec: [Architecture re-survey 2 fixes](../spec.md), stories 7–8.

Decisions: [decisions.md](../../architecture-review/decisions.md#re-survey-2-decided-2026-12-22) S9.

- [ ] `RateLimitApi.requireConfigured(Collection<String> names)`: throws `IllegalStateException` naming every missing limit. Javadoc on `check` keeps its `IllegalArgumentException` note.
- [ ] Identity calls it with `AuthRateLimit.values()` and media with `image-slot-user`, when their beans are built. No new module edge.
- [ ] `Bucket4jRateLimiterTest.requireConfiguredRefusesAnUnknownName` (and a passing case).
- [ ] `RateLimitPropertiesBindingTest` asserts every `AuthRateLimit` value and `image-slot-user` are bound from `application.yml`.
- [ ] security.md, Abuse protection, after the first bullet: *"Every rate-limit name a caller uses is checked against the configured limits when the application starts; a missing name stops startup. (auto: `Bucket4jRateLimiterTest`, `RateLimitPropertiesBindingTest`)"*
- [ ] `./mvnw verify` green.

**Contended writes:** none.

## Requirements → tests

| Requirement | Test |
|---|---|
| Story 7: startup refuses a missing name | `Bucket4jRateLimiterTest.requireConfiguredRefusesAnUnknownName` |
| Story 8: every name bound | `RateLimitPropertiesBindingTest` |
