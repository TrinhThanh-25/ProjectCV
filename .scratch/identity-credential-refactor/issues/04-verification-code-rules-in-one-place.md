# 04: Verification code rules in one place

**What to build:** no behaviour change. The Verification code lifetime (5 minutes), attempt cap (5) and the attempts → WRONG/EXPIRED decision move into `VerificationCodes`. `VerificationCodeService` and `EmailChangeWriter` use them; neither borrows the other's constants. Both repositories and each flow's claim order stay.

**Blocked by:** 02 (both change `VerificationCodeService.check` and `EmailChangeWriter.check`)

**Status:** ready-for-agent

Spec: [Identity credential refactor](../spec.md), stories 8–10, NFR 2.

Decisions: [decisions.md](../../architecture-review/decisions.md#re-survey-2-decided-2026-12-22) S5.

- [ ] Move `LIFETIME`, `MAX_ATTEMPTS` and the outcome decision into `VerificationCodes` (already a shared fault seam on `IntegrationTest`: keep its public shape spy-friendly).
- [ ] `VerificationCodesTest`: below the cap a wrong guess is WRONG, at the cap it is EXPIRED; lifetime is 5 minutes. No Spring.
- [ ] `./mvnw verify` green.

**Contended writes:** Verification code claims (paths unchanged).

## Requirements → tests

| Requirement | Test |
|---|---|
| Story 8: answers unchanged | `VerificationCodeRulesIT`, `EmailChangeRefusalsIT` (`wrongCodeThenRightCode`, `fiveWrongCodesBurnTheRightOne`, `noRowIsExpired`, `expiredCodeIsRefused`), `EmailVerificationIT` pass unchanged |
| Story 9 / NFR 4 / Required test: contended write, code claim | `VerificationCodeRaceIT`, `EmailChangeAttemptRaceIT` pass unchanged |
| Story 10 / NFR 2: rules without Spring | new `VerificationCodesTest` |
