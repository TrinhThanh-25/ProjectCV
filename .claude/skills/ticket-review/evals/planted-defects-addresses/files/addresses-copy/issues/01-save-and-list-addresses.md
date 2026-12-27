# 01: Save and list Addresses

**What to build:** a signed-in User saves Addresses and lists them. Their first Address becomes the Default address. The list shows the default first, then the newest created. Covers stories 1–3, 8 and 15 (P1).

**Blocked by:** None (can start immediately).

**Status:** ready-for-agent

Spec: [Addresses](../spec.md)

- [ ] A new `user` migration creates the addresses table with its CHECK constraints, the partial unique index allowing one default per User, and an index on the owning User (spec, Schema).
- [ ] `POST /api/v1/me/addresses` takes `recipientName`, `phone` and `line`. It returns 201 with `Location` and the Address (`id`, `recipientName`, `phone`, `line`, `isDefault`).
- [ ] `GET /api/v1/me/addresses` returns the caller's Addresses, unpaged, default first, then newest created first. It never includes another User's.
- [ ] Fields are trimmed. Recipient name 1–100, phone `^0[0-9]{9}$`, line 12–255. A failure returns 400 `VALIDATION_FAILED`.
- [ ] The first Address a User creates is the default. Later ones are not.
- [ ] Address lines are never logged, and phone numbers are masked.
- [ ] OpenAPI spec regenerated.
- [ ] Tests (HTTP seam unless stated):
  - create two, then list them and check the bodies, order and `isDefault`;
  - each field boundary returns 400;
  - User B's list doesn't show User A's Addresses;
  - an `OutputCaptureExtension` capture of a create holds no address line and no unmasked phone;
  - a second default row inserted through `IdentityDb` is rejected by the database.
