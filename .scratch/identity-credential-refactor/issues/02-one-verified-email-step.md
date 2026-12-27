# 02: One step marks an Email verified and grants Admin

**What to build:** no behaviour change. A new `VerifiedEmails` in `identity/internal/service` marks the current email verified, or switches to a proven Pending email, and grants Admin if the email is listed, in the caller's transaction, and Google takeover's account linking states one lock order. Verification code proof, Email change proof, Reset submit and Google takeover call it instead of the `UserRepository` update plus `AdminBootstrapService.grantIfListed`.

**Blocked by:** 01 (both change `PasswordResetTokenService.complete`)

**Status:** ready-for-agent

Spec: [Identity credential refactor](../spec.md), stories 3–5 and 14.

Decisions: [decisions.md](../../architecture-review/decisions.md#re-survey-2-decided-2026-12-22) S1, S4b.

- [ ] `VerifiedEmails`: mark verified (returns whether the row changed, as `markEmailVerified` does) and switch to a proven Pending email. Each grants Admin if listed.
- [ ] Callers: `VerificationCodeService`, `EmailChangeWriter`, `PasswordResetTokenService`, `GoogleAccountService`. Google takeover keeps granting on every link, also when the email was already verified.
- [ ] After this ticket only `VerifiedEmails` and startup bootstrap call `grantIfListed`.
- [ ] In `GoogleAccountService.linkExisting`, remove the contradicting "The User row first" comment so the comments state the order the code takes: Reset token and Pending email rows, then the User row.
- [ ] No new test: the four Admin-grant HTTP tests drive every path (spec, Testing Decisions).
- [ ] `./mvnw verify` green.

**Contended writes:** the four verification writes (paths unchanged).

## Requirements → tests

| Requirement | Test |
|---|---|
| Story 3: every path grants | `AdminBootstrapServiceIT.verifyGrantsAdmin`, `AdminBootstrapServiceIT.resetGrantsAdmin`, `AdminGrantPolicyIT.googleSignInGrantsAdmin`, `AdminGrantPolicyIT.emailChangeProofGrantsAdmin` pass unchanged |
| Story 4: no grant when not allowed | `AdminBootstrapServiceIT.unlistedGetsNothing`, `unverifiedGetsNothing`, `suspendedIsSkippedOnVerify`, `suspendedIsSkipped` pass unchanged |
| Story 14: lock-order comment matches concurrency.md | review |
| Story 5 / NFR 4 / Required test: contended write, verification | `AdminBootstrapRaceIT`, `VerificationCodeRaceIT`, `EmailChangeProofRaceIT`, `PasswordResetVerificationRaceIT`, `GoogleTakeoverRaceIT` pass unchanged |
