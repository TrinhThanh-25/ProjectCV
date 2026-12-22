# 05: One current-password check

**What to build:** no behaviour change. Change password and Email change start use one current-password check in `auth`: null hash → `IDENTITY_PASSWORD_NOT_SET`, `ensureNotLocked`, match, `recordFailure` → `IDENTITY_CURRENT_PASSWORD_INCORRECT`, returning the checked hash. Login is not changed.

**Blocked by:** none

**Status:** ready-for-agent

Spec: [Architecture re-survey 2 fixes](../spec.md), story 9.

Decisions: [decisions.md](../../architecture-review/decisions.md#re-survey-2-decided-2026-12-22) S3.

- [ ] Put the check on `PasswordService` or a small class beside it; `EmailChangeService` calls it (sub-package to `auth` stays as today's dependency, or move the check to the service root if it would add a new sub-package edge: architecture.md SHOULD).
- [ ] The suspension check order stays as today in both flows.
- [ ] `./mvnw verify` green.

**Contended writes:** password change and Email change start (paths unchanged).

## Requirements → tests

| Requirement | Test |
|---|---|
| Story 9: answers unchanged | `ChangePasswordIT`, `EmailChangeRefusalsIT`, `LoginLockoutIT` pass unchanged |
| Required test: contended write | `EmailChangeCredentialRaceIT`, `LoginAttemptConcurrencyIT` pass unchanged |
