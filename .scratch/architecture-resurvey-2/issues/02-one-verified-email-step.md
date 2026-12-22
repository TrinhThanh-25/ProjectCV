# 02: One step marks an Email verified and grants Admin

**What to build:** no behaviour change. A new `VerifiedEmails` in `identity/internal/service` marks the current email verified, or switches to a proven Pending email, and grants Admin if the email is listed, in the caller's transaction. Verification code proof, Email change proof, Reset submit and Google takeover call it instead of the `UserRepository` update plus `AdminBootstrapService.grantIfListed`.

**Blocked by:** 01 (both change `PasswordResetTokenService.complete`)

**Status:** ready-for-agent

Spec: [Architecture re-survey 2 fixes](../spec.md), story 3.

Decisions: [decisions.md](../../architecture-review/decisions.md#re-survey-2-decided-2026-12-22) S1.

- [ ] `VerifiedEmails` with two operations: mark verified (returns whether the row changed, as `markEmailVerified` does today) and switch to a proven Pending email. Each grants Admin if listed.
- [ ] Callers: `VerificationCodeService`, `EmailChangeWriter`, `PasswordResetTokenService`, `GoogleAccountService`. Google takeover keeps granting on every link, also when the email was already verified.
- [ ] No sub-package calls `grantIfListed` directly after this ticket, except bootstrap at startup.
- [ ] `VerifiedEmailsIT`: one call marks verified and grants Admin to a listed email; a non-listed email stays Buyer.
- [ ] `./mvnw verify` green.

**Contended writes:** the four verification writes (paths unchanged).

## Requirements → tests

| Requirement | Test |
|---|---|
| Story 3: every path grants | `AdminBootstrapServiceIT` and the `20261219-2040` grant tests pass unchanged; new `VerifiedEmailsIT` |
| Required test: contended write, verification | `VerificationCodeRaceIT`, `EmailChangeProofRaceIT`, `PasswordResetVerificationRaceIT`, `GoogleTakeoverRaceIT`, `AdminBootstrapRaceIT` pass unchanged |
