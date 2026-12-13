# 05: After the switch: notice, Sessions and Google kept, Recipient directory

**What to build:** after an Email change, the old address gets a notice, every Session keeps working, and Google sign-in still finds the same User. A rename now publishes `UserDisplayNameChangedEvent`, and `notification` keeps the Recipient directory up to date from it and from `UserEmailChangedEvent`. Covers stories 20, 21, 24 and 25 (P2).

**Blocked by:** 01, 03

**Status:** ready-for-agent

Spec: [Profile and avatar](../spec.md) (Modules → Events, `notification`; Further Notes)

- [ ] `notification` listens to `UserEmailChangedEvent` and emails a change notice to `oldEmail`. The email is Vietnamese, with HTML and plain-text parts, and holds no link that undoes the change. The listener sends from the event's own fields and never waits on the Recipient directory.
- [ ] `ProfileApi.rename` publishes `UserDisplayNameChangedEvent(userId, displayName, changedAt)` when the name actually changes. The record is in `identity`'s root package, annotated `@NamedInterface("events")`.
- [ ] `notification` updates only the Recipient's display name from that event, and only the Recipient's email from `UserEmailChangedEvent`. Each update sets its own field, so redelivery leaves the row as it is.
- [ ] A missing Recipient row is not created by these listeners. That is a delivery gap, and it is logged at WARN with the User ID.
- [ ] Out-of-order display-name events are accepted as last-delivered-wins (spec, Further Notes).
- [ ] Tests:
  - HTTP seam: after a switch, the mail captured for the old address is the change notice, and it names neither the code nor the full new address unmasked;
  - HTTP seam: a refresh token issued before the switch still refreshes, and the sessions list is unchanged;
  - HTTP seam: a User created through Google sign-in changes their email (after setting a password through Password reset) and signs in again with the same `sub`: same User, and the Linked Google account is unchanged. This is Google sign-in spec story 9;
  - HTTP seam: a rename publishes the event, and saving the same name publishes nothing;
  - `notification` module test (`@ApplicationModuleTest` with `Scenario`, as `RecipientDirectoryModuleIT` does): each event delivered twice leaves one Recipient row with the latest name and email, and the notice is sent from the event alone.

## Requirements → tests

The test names are planned: none of these tests exists yet, because the feature is not built.

| Requirement | Test |
|---|---|
| Story 20 | `EmailChangeNoticeIT.oldAddressGetsTheNotice` (to be written) |
| Story 21 | `EmailChangeNoticeIT.refreshTokenAndGoogleLinkSurviveTheSwitch` (to be written; takes over Google sign-in story 9) |
| Story 24 | `RecipientDirectoryModuleIT` (extended with the two events; to be written) |
| Story 25 | the same class, delivering each event twice |
| Required test: event listener delivered twice | `RecipientDirectoryModuleIT` (directory updates and the notice listener) |
| HTTP seam: a rename publishes, the same name publishes nothing | `DisplayNameChangedEventIT` (to be written) |

**Contended writes:** none. The notice listener writes nothing, and each Recipient update sets only its own field, so redelivery is harmless (spec, Further Notes accepts last-delivered-wins).
