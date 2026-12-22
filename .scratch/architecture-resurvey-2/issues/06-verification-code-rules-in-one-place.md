# 06: Verification code rules in one place

**What to build:** no behaviour change. The Verification code lifetime (5 minutes), attempt cap (5) and the attempts → WRONG/EXPIRED decision move into `VerificationCodes`. `VerificationCodeService` and `EmailChangeWriter` use them; neither borrows the other's constants. Both repositories and each flow's claim order stay.

**Blocked by:** 02 (both change `VerificationCodeService.check` and `EmailChangeWriter.check`)

**Status:** ready-for-agent

Spec: [Architecture re-survey 2 fixes](../spec.md), story 10, NFR 2.

Decisions: [decisions.md](../../architecture-review/decisions.md#re-survey-2-decided-2026-12-22) S5.

- [ ] Move `LIFETIME`, `MAX_ATTEMPTS` and the outcome decision into `VerificationCodes`.
- [ ] `VerificationCodesTest`: below the cap a wrong guess is WRONG, at the cap it is EXPIRED; lifetime is 5 minutes. No Spring.
- [ ] `./mvnw verify` green.

**Contended writes:** Verification code claims (paths unchanged).

## Requirements → tests

| Requirement | Test |
|---|---|
| Story 10: rules unchanged | `VerificationCodeRulesIT` passes unchanged; new `VerificationCodesTest` |
| NFR 2: lifetime and cap unchanged | `VerificationCodesTest`, `VerificationCodeRulesIT` |
| Required test: contended write, code claim | `VerificationCodeRaceIT`, `EmailChangeAttemptRaceIT` pass unchanged |
