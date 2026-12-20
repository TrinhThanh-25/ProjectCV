# 07: Merge the token helpers; stop testing through IdentityApi by accident

**What to build:** one `identity/internal/service/OpaqueTokens` (`generate()`, `hash(String)`) replaces `ResetTokens` and `RefreshTokens`.

**Blocked by:** None (can start immediately).

**Status:** ready-for-agent

Spec: [Architecture review refactor](../spec.md)

Decisions: [decisions.md](../decisions.md) Q5, Q6.

- [ ] Add `OpaqueTokens` in the service root; delete the two copies.
- [ ] `EmailVerificationIT` reads `email_verified_at` through `IdentityDb`; `IdentityApi` stays (architecture.md).

**Contended writes:** none.

## Requirements → tests

| Requirement | Test |
|---|---|
| Token generation and hash unchanged | new `OpaqueTokensTest`; existing sign-in and reset ITs |
