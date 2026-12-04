# 08: Password reset and Suspension clear the Pending email

**What to build:** a Password reset or a Suspension ends any Email change in progress, so a change started by someone who has lost access dies with that access. Covers story 21 (P2).

**Blocked by:** 03

**Status:** ready-for-agent

Spec: [Profile and avatar](../spec.md) (Email change rules)

- [ ] A Password reset deletes the User's `email_change_codes` row in the same transaction as its own update.
- [ ] A Suspension does the same, in the same transaction as its own conditional update (ADR-0029).
- [ ] Reinstatement brings back nothing.
- [ ] Tests (HTTP seam):
  - start an Email change, complete a Password reset: `pendingEmail` is null, and the old code returns 422 `USER_VERIFICATION_CODE_EXPIRED`;
  - start an Email change, have an Admin suspend and reinstate the User, sign in afresh: `pendingEmail` is null, and the old code returns `USER_VERIFICATION_CODE_EXPIRED`;
  - the row is gone in both cases (`IdentityDb`).
