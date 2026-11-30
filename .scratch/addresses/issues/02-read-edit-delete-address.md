# 02: Read, edit and delete an Address, with default promotion

**What to build:** a User opens, edits and deletes one of their Addresses. Deleting the Default address passes the role to the newest remaining Address, so a User with any Address always has one. Another User's Address is invisible. Covers stories 4–7 and 10 (P1).

**Blocked by:** 01

**Status:** ready-for-agent

Spec: [Addresses](../spec.md)

- [ ] `GET /api/v1/me/addresses/{id}` returns the Address.
- [ ] `PUT /api/v1/me/addresses/{id}` fully replaces `recipientName`, `phone` and `line` with the same validation as create, and returns 200 with the Address. Last write wins. The body has no `isDefault` or `version`.
- [ ] `DELETE /api/v1/me/addresses/{id}` hard-deletes it and returns 204. Delete locks the owning User's row before moving the default.
- [ ] Deleting the default promotes the remaining Address with the latest creation time, ties broken by the higher ID. Deleting the last Address leaves none.
- [ ] An unknown ID or another User's Address returns 404 `USER_ADDRESS_NOT_FOUND` on every method. The code is added to `UserErrorCode`.
- [ ] OpenAPI spec regenerated.
- [ ] Tests (HTTP seam):
  - get and edit, including a validation failure on edit;
  - create three, delete the default, and the newest remaining one is the default;
  - delete the last Address and the list is empty;
  - User B gets 404 on get, edit and delete of User A's Address;
  - an `OutputCaptureExtension` capture of an edit holds no address line and no unmasked phone.
