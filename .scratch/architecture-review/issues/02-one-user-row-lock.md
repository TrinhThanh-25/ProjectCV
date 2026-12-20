# 02: One User-row lock route

**What to build:** every account write locks the User row through `UserLocks.lock → LockedUser`.

**Blocked by:** None (can start immediately).

**Status:** ready-for-agent

Spec: [Architecture review refactor](../spec.md)

Decisions: [decisions.md](../decisions.md) Q3.

- [ ] Active and password-hash guards become `LockedUser` checks (`requireActive()`, `passwordHashIs()`).
- [ ] `UserLockService` (behind `UserLockApi`) delegates to `UserLocks`.
- [ ] Delete `UserRepository.lockById`, `lockIfActive`, `lockIfActiveWithPasswordHash` and the dead `lockIfPasswordHashIs`; delete `AuthService.lockActive` and `ensureNotSuspended`.
- [ ] Remove concurrency.md "Not yet on `UserLocks`" in the same commit.

**Contended writes:** sign-in, Seller registration, Address writes, password change and reset (existing race tests).

## Requirements → tests

| Requirement | Test |
|---|---|
| Lock order unchanged | `PasswordResetRaceIT`, `EmailChangeProofRaceIT`, `VerificationCodeRaceIT` |
| Decide on the locked row | `PasswordChangeResetRaceIT`, `EmailChangeCredentialRaceIT`, `GoogleLinkRaceIT` |
| Required test: contended write (Addresses, Seller registration) | `AddressRaceIT`, `AddressDefaultIT`, `SellerRegistrationTokenRaceIT`, `UserLockApiIT` |
