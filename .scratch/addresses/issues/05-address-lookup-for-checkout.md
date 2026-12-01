# 05: Address lookup for checkout

**What to build:** other modules can fetch one of a User's Addresses by ID, so that checkout (roadmap step 11) can copy it onto the Orders without reaching into `user`'s internals. Covers story 14 (P2).

**Blocked by:** 01

**Status:** done

Spec: [Addresses](../spec.md)

- [x] `user`'s public API gains `AddressApi.find(UserId, AddressId)`, returning an optional copy record with `recipientName`, `phone` and `line`.
- [x] An unknown ID or an Address owned by another User comes back empty.
- [x] The Modulith architecture tests stay green. No new dependency edge.
- [x] Tests (`AddressApi` seam, called directly from an integration test):
  - the owner gets the Address's fields;
  - another User gets empty;
  - an unknown ID gets empty.

## Requirements → tests

| Requirement | Test |
|---|---|
| Story 14 (lookup) | `AddressApiIT.ownerGetsFields`, `.otherUserGetsEmpty`, `.unknownIdGetsEmpty` |
| No new dependency edge | `ModularityTest` |

**Contended writes:** none. A read.
