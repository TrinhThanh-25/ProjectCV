# 03: The cap of 10 Addresses

**What to build:** a User can keep at most 10 Addresses. Saving an eleventh is refused with an error that tells the app to delete one first, even when two saves race. Covers story 9 (P1).

**Blocked by:** 01

**Status:** ready-for-agent

Spec: [Addresses](../spec.md)

- [ ] Create locks the owning User's row before counting their Addresses.
- [ ] Creating an eleventh Address returns 422 `USER_ADDRESS_LIMIT_REACHED`. The code is added to `UserErrorCode`.
- [ ] OpenAPI spec regenerated.
- [ ] Tests (HTTP seam):
  - the tenth create succeeds and the eleventh returns 422;
  - twelve creates released together from none (more than the cap, concurrency.md#conditional-updates) save exactly 10, two get 422, and one default remains.
