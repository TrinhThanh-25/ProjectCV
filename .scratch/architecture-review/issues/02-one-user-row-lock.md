# 02: One User-row lock route

**What to build:** every account write locks the User row through `UserLocks.lock → LockedUser`.

**Blocked by:** None (can start immediately).

**Status:** done

Spec: [Architecture review refactor](../spec.md)

Decisions: [decisions.md](../decisions.md) Q3.

- [x] Active and password-hash guards become `LockedUser` checks (`requireActive()`, `passwordHashIs()`).
- [x] `UserLockService` (behind `UserLockApi`) delegates to `UserLocks`.
- [x] Delete `UserRepository.lockById`, `lockIfActive`, `lockIfActiveWithPasswordHash` and the dead `lockIfPasswordHashIs`; delete `AuthService.lockActive` and `ensureNotSuspended`.
- [x] Remove concurrency.md "Not yet on `UserLocks`" in the same commit.

**Contended writes:** sign-in, Seller registration, Address writes, password change and reset (existing race tests).

## Requirements → tests

| Requirement | Test |
|---|---|
| Lock order unchanged | `PasswordResetRaceIT`, `EmailChangeProofRaceIT`, `VerificationCodeRaceIT` |
| Decide on the locked row | `PasswordChangeResetRaceIT`, `EmailChangeCredentialRaceIT`, `GoogleLinkRaceIT` |
| Required test: contended write (Addresses, Seller registration) | `AddressRaceIT`, `AddressDefaultIT`, `SellerRegistrationTokenRaceIT`, `UserLockApiIT` |
