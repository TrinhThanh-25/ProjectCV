# 05: Address lookup for checkout

**What to build:** other modules can fetch one of a User's Addresses by ID, so that checkout (roadmap step 11) can copy it onto the Orders without reaching into `user`'s internals. Covers story 14 (P2).

**Blocked by:** 01

**Status:** ready-for-agent

Spec: [Addresses](../spec.md)

- [ ] `user`'s public API gains `AddressApi.find(userId, addressId)`, returning an optional copy record with `recipientName`, `phone` and `line`.
- [ ] An unknown ID or an Address owned by another User comes back empty.
- [ ] Editing or deleting an Address publishes an `AddressChangedEvent(userId, addressId)` so that other modules can react.
- [ ] The Modulith architecture tests stay green. No new dependency edge.
- [ ] Tests (`AddressApi` seam, called directly from an integration test):
  - the owner gets the Address's fields;
  - another User gets empty;
  - an unknown ID gets empty.
