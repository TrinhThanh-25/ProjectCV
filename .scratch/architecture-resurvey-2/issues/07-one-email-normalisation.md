# 07: One email normalisation

**What to build:** no behaviour change. A static `Emails.normalise(String)` in `identity/internal/service`, null-safe like today's request records, replaces `strip().toLowerCase(Locale.ROOT)` in `LoginRequest`, `RegisterRequest`, `PasswordResetRequest`, `StartEmailChangeRequest`, `AdminEmails` and `GoogleIdTokenRules`.

**Blocked by:** none

**Status:** ready-for-agent

Spec: [Architecture re-survey 2 fixes](../spec.md), story 11.

Decisions: [decisions.md](../../architecture-review/decisions.md#re-survey-2-decided-2026-12-22) S6.

- [ ] `Emails.normalise` and `EmailsTest` (trims, lowercases with `Locale.ROOT`, keeps null).
- [ ] The six sites call it; the services' "must already be normalised" Javadoc points to it.
- [ ] `./mvnw verify` green.

**Contended writes:** none.

## Requirements → tests

| Requirement | Test |
|---|---|
| Story 11: one function | new `EmailsTest`; `RegisterAndLoginIT`, `PasswordResetIT`, `EmailChangeIT`, `GoogleSignInIT` pass unchanged |
