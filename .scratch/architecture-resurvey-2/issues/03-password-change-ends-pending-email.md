# 03: A password change ends the Pending email

**What to build:** a password change discards the User's Pending email, so its Verification code no longer proves. An open Email verification code is not touched, and no notice is sent. Decided by the user on 2026-12-22.

**Blocked by:** none

**Status:** ready-for-agent

Spec: [Architecture re-survey 2 fixes](../spec.md), stories 4–6, NFR 1, NFR 4.

Decisions: [decisions.md](../../architecture-review/decisions.md#re-survey-2-decided-2026-12-22) S4a.

- [ ] Tests first: `EmailChangeClearedIT.passwordChangeClearsPendingEmail`, `EmailChangeProofRaceIT.proofRacingAPasswordChange`, `ChangePasswordIT.passwordChangeKeepsEmailVerificationCode`.
- [ ] `AccountService.changePassword`: discard the Pending email (`EmailChangeWriter.Target.ofUser`) after `resetTokens.deleteByUserId` and before `locks.lock`, keeping concurrency.md's order. Update its Javadoc.
- [ ] concurrency.md, Locking rule, third bullet: *"A credential change ends the credentials issued against the old one: a password change deletes the User's open Reset link and the Pending email, and a Reset submit or an unverified Google takeover deletes the Pending email. (review; auto: `EmailChangeClearedIT`)"*
- [ ] `CONTEXT.md` **Pending email**: "or when a Password reset clears it" → "or when a Password reset, a password change or a Google takeover clears it".
- [ ] Update `EmailChangeCredentialRaceIT.startVerifiedBeforeAPasswordChangeIsRefused`'s Javadoc if it cites the old rule; do not weaken it.
- [ ] `./mvnw verify` green.

**Contended writes:** password change against Email change proof; password change against Reset submit.

## Requirements → tests

| Requirement | Test |
|---|---|
| Story 4 / NFR 1: change clears Pending email | `EmailChangeClearedIT.passwordChangeClearsPendingEmail` |
| Story 5 / NFR 4: proof racing a change | `EmailChangeProofRaceIT.proofRacingAPasswordChange` |
| Story 6: Verification code survives | `ChangePasswordIT.passwordChangeKeepsEmailVerificationCode` |
| Required test: contended write, change vs Reset submit | `PasswordChangeResetRaceIT` passes unchanged |
| Required test: contended write, change vs Email change start | `EmailChangeCredentialRaceIT` passes unchanged |
