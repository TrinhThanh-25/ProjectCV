# 02: Read, edit and delete an Address, with default promotion

**What to build:** a User opens, edits and deletes one of their Addresses. Deleting the Default address passes the role to the newest remaining Address, so a User with any Address always has one. Another User's Address is invisible. Covers stories 4–7 and 10 (P1).

**Blocked by:** 01

**Status:** done

Spec: [Addresses](../spec.md)

- [x] `GET /api/v1/me/addresses/{id}` returns the Address.
- [x] `PUT /api/v1/me/addresses/{id}` fully replaces `recipientName`, `phone` and `line` with the same validation as create, and returns 200 with the Address. Last write wins. The body has no `isDefault` or `version`.
- [x] `DELETE /api/v1/me/addresses/{id}` hard-deletes it and returns 204. Delete locks the owning User's row before moving the default.
- [x] Deleting the default promotes the remaining Address with the latest creation time, ties broken by the higher ID. Deleting the last Address leaves none.
- [x] An unknown ID or another User's Address returns 404 `USER_ADDRESS_NOT_FOUND` on every method. The code is added to `UserErrorCode`.
- [x] OpenAPI spec regenerated.
- [x] Tests (HTTP seam):
  - get and edit, including a validation failure on edit;
  - create three, delete the default, and the newest remaining one is the default;
  - delete the last Address and the list is empty;
  - User B gets 404 on get, edit and delete of User A's Address;
  - an `OutputCaptureExtension` capture of an edit holds no address line and no unmasked phone.

## Requirements → tests

| Requirement | Test |
|---|---|
| Stories 4–5 (read, edit) | `AddressDetailIT.getsAndEdits` |
| Stories 6–7, 10 (delete, promotion) | `AddressDetailIT.deletingDefaultPromotesNewest`, `.deletingNonDefaultKeepsDefault`, `.deletingLastLeavesNone` |
| Required test: ownership, 404 for another User's Address | `AddressDetailIT.anotherUsersAddressIsInvisible`, `.unknownIdIsNotFound` |
| NFR Observability | `AddressDetailIT.editLogsNoPersonalData` |
| Required test: secured endpoint, 401 | `AddressDetailIT.needsAuthentication` |

**Contended writes:** 

- **A delete moving the default while a create or another delete runs.** The delete locks the owning User's row first, but no race test exists for delete against create or delete. This is a gap found by the standards review, not covered here (follow-up test: `AddressDeleteRaceIT`).
