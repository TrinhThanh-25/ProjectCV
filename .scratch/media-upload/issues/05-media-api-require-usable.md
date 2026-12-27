# 05: MediaApi.requireUsable

**What to build:** other modules can check, in one call, that a set of Image IDs are all the caller's own confirmed Images before attaching them. Anything else is refused the same way, without saying which ID or why. This is the contract avatar (step 5) builds against. Covers story 11 (P1).

**Blocked by:** 03

**Status:** done

Spec: [Media upload](../spec.md) (Implementation Decisions → Modules)

- [x] `media`'s public API gains `MediaApi.requireUsable(Set<UUID> imageIds, UUID ownerId)`.
- [x] It throws a domain exception with `MEDIA_IMAGE_NOT_USABLE` (422) if any ID is unknown, owned by someone else or still `PENDING`. An empty set passes.
- [x] It runs as one query over `(owner_id, status)`, not one query per ID.
- [x] `MEDIA_IMAGE_NOT_USABLE` is added to `MediaErrorCode` (created by whichever ticket adds the first code, with the convention test and the OpenAPI `code` enum covering it), and the OpenAPI spec is regenerated.
- [x] Tests (integration, calling the API directly; it has no caller yet):
  - an own confirmed Image passes, and two own confirmed Images pass;
  - an own `PENDING` Image, another User's confirmed Image, an unknown ID, and a mix of one good and one bad ID each throw `MEDIA_IMAGE_NOT_USABLE`;
  - an empty set passes.

## Requirements → tests

| Requirement | Test |
|---|---|
| Own confirmed Images pass; others refused | `MediaApiIT.ownConfirmedPass`, `.pendingRefused`, `.foreignRefused`, `.unknownRefused`, `.mixRefused`, `.emptyPasses` |

**Contended writes:** none. A read.
