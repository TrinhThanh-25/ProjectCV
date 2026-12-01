# 07: Notice to the old address. Sessions and Google sign-in kept

**What to build:** when an Email change takes effect, the old address gets a notice that the email was changed, so a hijacked account is noticed. The User stays signed in everywhere, and Google sign-in keeps recognising them. Covers stories 19 and 20 (P2).

**Blocked by:** 03

**Status:** ready-for-agent

Spec: [Profile and avatar](../spec.md) (Modules, Email change rules)

- [ ] `notification` listens to `UserEmailChangedEvent` and emails a change notice to `oldEmail`. The email is Vietnamese, with HTML and plain-text parts, and holds no link that undoes the change.
- [ ] The listener sends from the event's own fields and never waits on the Recipient directory.
- [ ] Tests (HTTP seam):
  - after a switch, the mail captured for the old address is the change notice, and it names neither the code nor the full new address unmasked;
  - a refresh token issued before the switch still refreshes, and the sessions list is unchanged;
  - a User created through Google sign-in changes their email (after setting a password through Password reset) and signs in again with the same `sub`: same User, and the Linked Google account is unchanged. This is Google sign-in spec story 9.
