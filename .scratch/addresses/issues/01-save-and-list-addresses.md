# 01: Save and list Addresses

**What to build:** a signed-in User saves Addresses and lists them. Their first Address becomes the Default address. The list shows the default first, then the newest created. Covers stories 1–3, 8 and 15 (P1).

**Blocked by:** None (can start immediately).

**Status:** ready-for-agent

Spec: [Addresses](../spec.md)

- [x] A new `user` migration creates the addresses table with its CHECK constraints, the partial unique index allowing one default per User, and an index on the owning User (spec, Schema).
- [ ] `POST /api/v1/me/addresses` takes `recipientName`, `phone` and `line`. It returns 201 with the Address in the body and no `Location` header (api.md#methods-and-status-codes) (`id`, `recipientName`, `phone`, `line`, `isDefault`).
- [x] `GET /api/v1/me/addresses` returns the caller's Addresses, unpaged, default first, then newest created first. It never includes another User's.
- [x] Fields are trimmed. Recipient name 1–100, phone `^0[0-9]{9}$`, line 12–255. A failure returns 400 `VALIDATION_FAILED`.
- [x] The first Address a User creates is the default. Later ones are not.
- [x] Address lines are never logged, and phone numbers are masked.
- [x] OpenAPI spec regenerated.
- [x] Tests (HTTP seam unless stated):
  - create two, then list them and check the bodies, order and `isDefault`;
  - each field boundary returns 400;
  - User B's list doesn't show User A's Addresses;
  - an `OutputCaptureExtension` capture of a create holds no address line and no unmasked phone;
  - a second default row inserted through `IdentityDb` is rejected by the database.

## Requirements → tests

| Requirement | Test |
|---|---|
| Stories 1–3 (create, list order, default first) | `AddressesIT.createsAndLists`, `.listsOnlyOwn` |
| Story 15 and validation (trim, boundaries) | `AddressesIT.trimsFields`, `.rejectsInvalidFields`, `.acceptsBoundaries` |
| Story 8 (first is default) | `AddressDefaultIT.firstIsDefaultRegardless` |
| NFR Observability: no address line or unmasked phone in logs | `AddressesIT.logsNoPersonalData` |
| Schema: one default per User | `AddressesIT.databaseAllowsOneDefault` |
| Required test: secured endpoint, 401 | `AddressesIT.needsAuthentication` |
| Required test: heavy read, N+1 guard (the list) | none exists (standards review IMP-07) |
| No `Location` header on create | fixed by commit 7f8fb33 on `claude/fix-user-module-review-262f09` (not yet merged into this branch) |

**Contended writes:** 

- **The first Address becoming the default under concurrent creates:** covered by ticket 03's `AddressCapIT.racingCreatesStopAtTen`, which asserts one default remains.

**Review note (2026-12-05):** the first checkbox (create returns 201 with no `Location` header) stays unticked: the fix is commit 7f8fb33 on `claude/fix-user-module-review-262f09` and is not merged into this branch yet. Tick it and set the ticket `done` when it is.
