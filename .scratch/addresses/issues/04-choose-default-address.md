# 04: Choose the Default address

**What to build:** a User makes any of their Addresses the Default address, either from the list or when saving a new Address, so that checkout preselects the one they use most. Covers stories 11–13 (P2).

**Blocked by:** 02

**Status:** ready-for-agent

Spec: [Addresses](../spec.md)

- [ ] `POST /api/v1/me/addresses/{id}/make-default` makes that Address the default and clears the old one. It returns 204, and repeating it returns 204 with no change. It locks the owning User's row first.
- [ ] `POST /api/v1/me/addresses` accepts an optional `isDefault`. `true` takes the default over. The first Address is the default regardless.
- [ ] Another User's Address or an unknown ID returns 404 `USER_ADDRESS_NOT_FOUND`.
- [ ] A violation of the one-default index maps to 409 `USER_ADDRESS_DEFAULT_CONFLICT`, inside `user` (not in `platform`).
- [ ] OpenAPI spec regenerated.
- [ ] Tests (HTTP seam):
  - make the second Address the default, twice, and exactly one default remains;
  - create with `isDefault: true` and it takes the default over;
  - two make-default calls on different Addresses, released together, leave exactly one default;
  - User B gets 404 on make-default of User A's Address;
  - make-default without a token gets 401;
  - a make-default that meets a default moved by a writer that skipped the lock gets 409 `USER_ADDRESS_DEFAULT_CONFLICT`.
