# 10: Recipient directory follows Profile and Email changes

**What to build:** after a rename or an Email change, the platform emails the User at their current address and greets them by their current name. A repeated event delivery does no harm. Covers stories 23 and 24 (P2).

**Blocked by:** 01, 03

**Status:** ready-for-agent

Spec: [Profile and avatar](../spec.md) (Modules, Further Notes)

- [ ] `PUT /api/v1/me` publishes `UserDisplayNameChangedEvent(userId, displayName, changedAt)` when the name actually changes. The record is public API in `user`.
- [ ] `notification` updates only the Recipient's display name from that event, and only the Recipient's email from `UserEmailChangedEvent`. Each update sets its own field, so redelivery leaves the row as it is.
- [ ] A missing Recipient row is not created by these listeners. That is a delivery gap, and it is logged at WARN with the User ID.
- [ ] Out-of-order display-name events are accepted as last-delivered-wins (spec Further Notes).
- [ ] Tests:
  - `notification` module test (`@ApplicationModuleTest` with `Scenario`, as `RecipientDirectoryModuleIT` does): each event delivered twice leaves one Recipient row with the latest name and email;
  - HTTP seam: a rename publishes the event, and saving the same name publishes nothing.
