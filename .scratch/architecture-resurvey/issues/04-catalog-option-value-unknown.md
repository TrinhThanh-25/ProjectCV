# 04: Option edit answers CATALOG_OPTION_VALUE_UNKNOWN

**What to build:** `PUT /api/v1/seller/products/{id}/options/{optionId}` with a value ID that is not one of this Option's, or is repeated, answers 422 `CATALOG_OPTION_VALUE_UNKNOWN` and leaves the Option unchanged. Catalog no longer depends on platform's exception types.

**Blocked by:** None (can start immediately)

**Status:** done

Spec: [Architecture re-survey fixes](../spec.md), stories 9–11.

Decisions: [decisions.md](../../architecture-review/decisions.md#re-survey-decided-2026-12-22) R6 (code and status approved by the user 2026-12-22). Rules: api.md error codes, ADR-0019, ADR-0037, the error-code draft ADR.

- [x] Catalog's error codes gain `CATALOG_OPTION_VALUE_UNKNOWN`, 422, with a description that reads as the problem title.
- [x] The Option edit throws it for an unknown and for a repeated value ID.
- [x] Remove `platform::exception` from catalog's `allowedDependencies`; update catalog's row in the architecture.md module table in the same commit.
- [x] Regenerate the committed OpenAPI spec.
- [x] `./mvnw verify` green.

**Contended writes:** Option edit vs Variant create (unchanged path; row below).

## Requirements → tests

| Requirement | Test |
|---|---|
| Story 9: unknown value ID, 422, Option unchanged | new `ProductOptionEditIT.unknownValueIdIs422` |
| Story 10: repeated value ID, 422, Option unchanged | new `ProductOptionEditIT.repeatedValueIdIs422`; replaces `foreignValueIdIs400` (its unknown-ID case is now `unknownValueIdIs422`) |
| Story 11: no `platform::exception` edge | `ModularityTest` passes |
| Error code naming | `ErrorCodeConventionTest` passes |
| Required test: contended write | `OptionsLockRaceIT` passes unchanged |
