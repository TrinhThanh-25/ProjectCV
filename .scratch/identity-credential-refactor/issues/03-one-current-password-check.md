# 03: One current-password check

**What to build:** no behaviour change. Change password and Email change start use one current-password check in `auth`: no password set → `IDENTITY_PASSWORD_NOT_SET`, `ensureNotLocked`, match, `recordFailure` → `IDENTITY_CURRENT_PASSWORD_INCORRECT`, returning the checked hash. Login is not touched.

**Blocked by:** none

**Status:** ready-for-agent

Spec: [Identity credential refactor](../spec.md), stories 6–7.

Decisions: [decisions.md](../../architecture-review/decisions.md#re-survey-2-decided-2026-12-22) S3.

- [ ] Put the check on `PasswordService` or a small class beside it. `EmailChangeService` already depends on `auth` for `LoginAttemptService`, so no new sub-package edge appears; if one would, put the check in the service root (architecture.md SHOULD).
- [ ] Each flow keeps its own suspension check, in today's order.
- [ ] `./mvnw verify` green.

**Contended writes:** password change and Email change start (paths unchanged).

## Requirements → tests

| Requirement | Test |
|---|---|
| Story 6 / NFR 1: answers unchanged | `ChangePasswordIT`, `EmailChangeRefusalsIT` (`wrongPasswordIsRefusedAndLocks`, `suspendedUserIsRefused`, `parallelWrongPasswordsLockTheAccount`, `passwordlessUserIsToldToSetOne`), `GooglePasswordlessUserIT`, `LoginLockoutIT` pass unchanged |
| Story 7 / NFR 4 / Required test: contended write | `EmailChangeCredentialRaceIT`, `PasswordChangeResetRaceIT`, `LoginAttemptConcurrencyIT` pass unchanged |
