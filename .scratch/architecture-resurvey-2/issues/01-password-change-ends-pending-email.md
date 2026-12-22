# 01: A password change ends the Pending email

**What to build:** a password change discards the User's Pending email, so its Verification code no longer proves. An open Email verification code is not touched, and no notice is sent. Decided by the user on 2026-12-22.

**Blocked by:** none

**Status:** ready-for-agent

Spec: [Password change and rate-limit names](../spec.md), stories 1–3, NFR 1, NFR 3.

Decisions: [decisions.md](../../architecture-review/decisions.md#re-survey-2-decided-2026-12-22) S4a.

- [x] Tests first: `EmailChangeClearedIT.passwordChangeClearsPendingEmail`, `EmailChangeProofRaceIT.proofRacingAPasswordChange`, `ChangePasswordIT.passwordChangeKeepsEmailVerificationCode`.
- [x] `AccountService.changePassword`: discard the Pending email (`EmailChangeWriter.Target.ofUser`) after `resetTokens.deleteByUserId` and before `locks.lock`, keeping concurrency.md's order. Update its Javadoc, and rejoin its broken comment wrap ([identity-credential-refactor](../../identity-credential-refactor/spec.md) story 14, decisions.md S4b).
- [x] concurrency.md: move the two `## Planned` › Credential changes bullets into the Locking rule's credential-change bullet, tagged `(auto: EmailChangeClearedIT, ChangePasswordIT)`, and delete the Planned subsection.
- [x] `CONTEXT.md` **Pending email**: "or when a Password reset clears it" → "or when a Password reset, a password change or a Google takeover clears it".
- [x] Update `EmailChangeCredentialRaceIT.startVerifiedBeforeAPasswordChangeIsRefused`'s Javadoc if it cites the old rule; do not weaken it.
- [x] `./mvnw verify` green.

**Contended writes:** password change against Email change proof; password change against Reset submit.

## Requirements → tests

| Requirement | Test |
|---|---|
| Story 1 / NFR 1: change clears Pending email | `EmailChangeClearedIT.passwordChangeClearsPendingEmail` |
| Story 2 / NFR 3: proof racing a change | `EmailChangeProofRaceIT.proofRacingAPasswordChange` |
| identity-credential-refactor story 14: comment wrap rejoined | review |
| Story 3: Verification code survives | `ChangePasswordIT.passwordChangeKeepsEmailVerificationCode` |
| Required test: contended write, change vs Reset submit | `PasswordChangeResetRaceIT` passes unchanged |
| Required test: contended write, change vs Email change start | `EmailChangeCredentialRaceIT` passes unchanged |
