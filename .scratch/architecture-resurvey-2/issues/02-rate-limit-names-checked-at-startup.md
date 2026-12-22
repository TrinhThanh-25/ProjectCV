# 02: Rate-limit names checked at startup

**What to build:** the application refuses to start when a rate-limit name a caller uses is not configured, and the binding test covers every name in use.

**Blocked by:** none

**Status:** ready-for-agent

Spec: [Password change and rate-limit names](../spec.md), stories 4–5.

Decisions: [decisions.md](../../architecture-review/decisions.md#re-survey-2-decided-2026-12-22) S9.

- [ ] `RateLimitApi.requireConfigured(Collection<String> names)`: throws `IllegalStateException` naming every missing limit. Javadoc on `check` keeps its `IllegalArgumentException` note.
- [ ] Identity calls it with `AuthRateLimit.values()` and media with `image-slot-user`, when their beans are built. No new module edge.
- [ ] `Bucket4jRateLimiterTest.requireConfiguredRefusesAnUnknownName` (and a passing case).
- [ ] `RateLimitPropertiesBindingTest` asserts every `AuthRateLimit` value and `image-slot-user` are bound from `application.yml`.
- [ ] security.md: move the `## Planned` **Rate-limit names** bullet up into Abuse protection, after the first bullet, tagged `(auto: Bucket4jRateLimiterTest, RateLimitPropertiesBindingTest)`.
- [ ] `./mvnw verify` green.

**Contended writes:** none.

## Requirements → tests

| Requirement | Test |
|---|---|
| Story 4: startup refuses a missing name | `Bucket4jRateLimiterTest.requireConfiguredRefusesAnUnknownName` |
| Story 5: every name bound | `RateLimitPropertiesBindingTest` |
