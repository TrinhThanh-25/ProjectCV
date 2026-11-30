# 03: The cap of 10 Addresses

**What to build:** a User can keep at most 10 Addresses. Saving an eleventh is refused with an error that tells the app to delete one first, even when two saves race. Covers story 9 (P1).

**Blocked by:** 01

**Status:** done

Spec: [Addresses](../spec.md)

- [x] Create locks the owning User's row before counting their Addresses.
- [x] Creating an eleventh Address returns 422 `USER_ADDRESS_LIMIT_REACHED`. The code is added to `UserErrorCode`.
- [x] OpenAPI spec regenerated.
- [x] Tests (HTTP seam):
  - the tenth create succeeds and the eleventh returns 422;
  - twelve creates released together from none (more than the cap, concurrency.md#conditional-updates) save exactly 10, two get 422, and one default remains.

## Requirements → tests

| Requirement | Test |
|---|---|
| Story 9 (cap of 10) | `AddressCapIT.eleventhIsRefused` |
| Story 9, race (more than the cap) | `AddressCapIT.racingCreatesStopAtTen` (12 creates, exactly 10 saved, one default) |

**Contended writes:** 

- **Creates racing the cap.** `AddressCapIT.racingCreatesStopAtTen` releases 12 creates together and asserts 10 saved, 2 refused and one default.
