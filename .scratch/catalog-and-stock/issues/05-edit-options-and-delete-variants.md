# 05: Edit Options and delete Variants

**What to build:** a Seller renames an Option and its values, adds values at any time, and removes a value no Variant uses. Before building Variants they can remove a whole Option, and before first publishing they can delete a Variant. Once a Product has been published, its Variants stay: the Seller sets On-hand to 0 instead. Covers stories 28–32 (P2).

**Blocked by:** 04 (the Variant-published rule needs publishing; every P1 ticket comes first)

**Status:** ready-for-agent

Spec: [Catalog and stock](../spec.md) (Option and Variant rules, API contract)

- [x] `CatalogErrorCode` adds `CATALOG_OPTION_VALUE_IN_USE` (409) and `CATALOG_VARIANT_PUBLISHED` (409).
- [x] `PUT /{id}/options/{optionId}` `{ name, values: [{ id?, value }] }`: full replace under the Product row lock. A value with an `id` of this Option is kept and may be renamed, one without is added, and one left out is removed. An `id` that isn't this Option's is 400. Removing a value a Variant uses is 409 `CATALOG_OPTION_VALUE_IN_USE`, nothing changed. Name 1–30, each value 1–50, 1–20 values unique ignoring case, else 400 `VALIDATION_FAILED`. Allowed with Variants. Returns 200 with the Option.
- [x] `DELETE /{id}/options/{optionId}`: 204, or 409 `CATALOG_OPTIONS_LOCKED` once a Variant exists. Its values go with it.
- [x] `DELETE /{id}/variants/{variantId}`: under the Product row lock, 204 while `first_published_at` is null, deleting the Variant, its option links and its `stocks` row (`InventoryApi.delete`) in one transaction. Otherwise 409 `CATALOG_VARIANT_PUBLISHED`.
- [x] The committed OpenAPI spec is regenerated.

**Contended writes:** removing an Option value against a Variant create that uses it, deleting a Variant against a publish (both under the Product row lock)

| Requirement | Test |
|---|---|
| Story 28 | `ProductOptionEditIT.renamesOptionAndValuesAndAddsValue` (Variants keep their value IDs) |
| Story 29 | `ProductOptionEditIT.removingUsedValueIs409`, `ProductOptionEditIT.removesUnusedValue` |
| Story 30 | `ProductOptionEditIT.deletesOptionWithoutVariants`, `ProductOptionEditIT.deletingOptionWithVariantsIsLocked` |
| NFR: limits at each boundary (Option `PUT`) | `ProductOptionEditIT.invalidInputIsRejectedAtEachBoundary` (same cases as ticket 03's Option test) |
| Stories 31, 32 | `VariantDeleteIT.deletesVariantOfNeverPublishedProduct` (`stocks` row gone), `VariantDeleteIT.publishedVariantCannotBeDeleted` (publish, then hide) |
| Story 10 (these endpoints) / Required test: ownership rule | `ProductOptionEditIT.otherShopsOptionIs404`, `VariantDeleteIT.otherShopsVariantIs404` |
| NFR: value removal vs Variant create under concurrency | `OptionsLockRaceIT.removeValueRacesVariantCreate` (extended) |
| NFR: Variant delete vs publish under concurrency | `PublishRaceIT.deleteRacesPublish` (extended) |
| Required test: contended write path | `OptionsLockRaceIT`, `PublishRaceIT` (extended) |
| Required test: secured endpoint, 401 | `SecuredEndpointsIT` |
