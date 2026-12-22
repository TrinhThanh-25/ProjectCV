# 05: One email normalisation

**What to build:** no behaviour change. A static `Emails.normalise(String)` in `identity/internal/service`, null-safe like today's request records, replaces `strip().toLowerCase(Locale.ROOT)` in `LoginRequest`, `RegisterRequest`, `PasswordResetRequest`, `StartEmailChangeRequest`, `AdminEmails` and `GoogleIdTokenRules`.

**Blocked by:** none

**Status:** ready-for-agent

Spec: [Identity credential refactor](../spec.md), stories 11–13.

Decisions: [decisions.md](../../architecture-review/decisions.md#re-survey-2-decided-2026-12-22) S6.

- [ ] Add `RegisterAndLoginIT.loginEmailIsNormalised` first and see it green on today's code.
- [ ] `Emails.normalise` and `EmailsTest` (trims, lower-cases with `Locale.ROOT`, keeps null).
- [ ] The six sites call it; the services' "must already be normalised" Javadoc points to it.
- [ ] `./mvnw verify` green.

**Contended writes:** none.

## Requirements → tests

| Requirement | Test |
|---|---|
| Story 11: entry points unchanged | `PasswordResetIT.emailIsNormalised`, `IdentityRulesIT.targetNormalised`, `RegisterConcurrencyIT`, `GoogleLinkExistingUserIT.emailIsNormalisedBeforeMatching`, `GoogleIdTokenRulesTest.identityIsNormalised`, `VerificationResetIdempotencyIT` pass unchanged |
| Story 12: login normalises | new `RegisterAndLoginIT.loginEmailIsNormalised` |
| Story 13: one function | new `EmailsTest` |
