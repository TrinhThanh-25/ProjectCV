# 02: Product owns its lifecycle guards

**What to build:** the rules for what may happen to a Product in each state live on `Product` and are checked by a plain unit test. Publishing, hiding, archiving, replacing a Product's Images, deleting a Variant and editing Options accept and refuse exactly as before. A Variant's response is built in one place.

**Blocked by:** None (can start immediately)

**Status:** ready-for-agent

Spec: [Architecture re-survey fixes](../spec.md), stories 5–7, NFR 4.

Decisions: [decisions.md](../../architecture-review/decisions.md#re-survey-decided-2026-12-22) R4. Rules: ADR-0012 (entity guards allowed, see `User`), ADR-0039 (record factories), concurrency.md. Term: **Product** in CONTEXT.md (an `ACTIVE` Product always has at least one Variant and one Image).

- [ ] `Product` gains guarded transitions: publish (no-op when `ACTIVE`; otherwise needs a Variant, an Image and an active Shop), hide (from `ACTIVE` only), archive, replace (an `ACTIVE` Product may not end with no Image), may-delete-Variant (not after first publication), may-edit-Options (not once a Variant exists), not-archived.
- [ ] Each guard throws the domain exception and error code used today; no response changes.
- [ ] Services keep locking through `ProductLocks` and fetch the facts each guard takes. Guards run after the Product lock, never before.
- [ ] One `VariantView` factory replaces the two builders.
- [ ] No test is weakened or deleted.
- [ ] `./mvnw verify` green.

**Contended writes:** publish vs Variant delete, publish vs hide/archive, Option edit vs Variant create. Each has a row below.

## Requirements → tests

| Requirement | Test |
|---|---|
| Story 5: rules unchanged over HTTP | `ProductPublishIT`, `ProductStatusIT`, `ProductOptionIT`, `ProductOptionEditIT`, `SellerProductIT` pass unchanged |
| Story 6: every transition and refusal, no Spring | new `ProductTest` (one test per transition and per refusal, incl. publish-when-`ACTIVE` no-op) |
| Story 7: one `VariantView` builder | `ProductVariantIT`, `VariantStockIT`, `VariantDeleteIT`, `VariantIdempotencyIT` pass unchanged |
| NFR 4 / Required test: contended write, publish vs Variant delete | `PublishRaceIT`, `ProductPublishRaceIT` pass unchanged |
| Required test: contended write, Option edit vs Variant create | `OptionsLockRaceIT`, `CatalogConcurrencyRaceIT` pass unchanged |
