# 03: Create and read my Shop

**What to build:** the `shop` module is born. A Seller creates their one Shop with a name, an optional description and an address line, and reads it back. The Shop gets a readable ASCII slug made from its name, with a number added on a collision. A second Shop, a name already taken in any case, invalid input and a caller who isn't a Seller are each refused with a clear code. Covers stories 7–15 (P1).

**Blocked by:** 02 (real Sellers and `SellerSupport`)

**Status:** ready-for-agent

Spec: [Seller shop](../spec.md) (Shop rules, Schema, API contract)

- [ ] Create the new module `shop`. `package-info` allows `shared`, `media`, `identity::api` and `identity::id` (ADR-0037). In the same commit, change architecture.md's `shop` row, and the edge list in the identity ADR.
- [ ] Migration for `shops`, as in the spec's Schema section:
  - unique `owner_id`
  - unique index on `lower(name)`
  - unique `slug`
  - `status` check `ACTIVE`/`INACTIVE`
  - audit columns and `version`

  Add `shops` to persistence.md's table ownership map and to `TableOwnershipTest`. Change persistence.md's business status for the Shop from `SUSPENDED` to `ACTIVE`/`INACTIVE`, with `SUSPENDED` planned.
  Constraint names follow persistence.md: `uk_shops_owner_id`, `fk_shops_owner_id`, `uk_shops_lower_name`, `uk_shops_slug`, `ck_shops_status`.
- [ ] New ADR, "One Shop per Seller without a members table". security.md's "Shop membership" line changes to match.
- [ ] `ShopErrorCode`: `SHOP_NOT_FOUND` (404), `SHOP_ALREADY_EXISTS` (409), `SHOP_NAME_TAKEN` (409).
- [ ] `POST /api/v1/seller/shop` returns 201 with the Shop, with no `Location`. The body takes `logoImageId` and `bannerImageId` already, and checks them with `MediaApi.requireUsable`, so ticket 04 only adds the `PUT`.
- [ ] `GET /api/v1/seller/shop` returns 200, or 404 `SHOP_NOT_FOUND`.
- [ ] The Shop body is `{ id, name, slug, description, addressLine, logo, banner, status, createdAt }`.
- [ ] Validation: name trimmed, 1–100 characters. Description trimmed, at most 2000, and blank is stored as null. Address line trimmed, 12–255.
- [ ] Slug function, following the spec's rules: NFD, `đ`→`d`, runs of other characters → `-`, at most 100 characters, `shop` if nothing is left. Collisions get the lowest free suffix. On a slug conflict the create retries once, then returns `SHOP_NAME_TAKEN`. The constraint name decides which code is returned.
- [ ] The Shop's ID and the owner's ID are logged at INFO on create.
- [ ] `SellerSupport` gains a "create a Shop" step. The committed OpenAPI spec is regenerated.

**Contended writes:** one Shop per Seller (`owner_id`), Shop name (`lower(name)`), slug (`slug`)

| Requirement | Test |
|---|---|
| Stories 7, 8, 12 | `SellerShopIT.createsAndReadsShop`, `SellerShopIT.noShopYetIs404` |
| Story 9 | `SellerShopIT.secondShopIsRefused` |
| Spec API contract: `POST` with images | `SellerShopIT.createWithLogoAndBanner`, `SellerShopIT.createWithUnusableImageIs422` (another User's, `PENDING`, unknown) |
| Story 10 | `SellerShopIT.nameTakenInAnyCase` |
| Story 11 | `SellerShopIT.invalidInputIsRejectedAtEachBoundary` (each boundary), `ShopProfileIT.invalidInputIsRejectedOnPut` |
| Story 13 | `SellerShopIT.buyerWithoutSellerIs403` |
| Story 14 | `ShopSlugsTest` (diacritics, `đ`, punctuation, separators, length, no letters), `SellerShopIT.slugFromVietnameseName` |
| Story 15 | `SellerShopIT.foldedCollisionGetsSuffix` |
| NFR: one Shop per Seller under concurrency | `ShopCreateRaceIT` |
| NFR: unique name under concurrency | `ShopNameRaceIT` |
| NFR: slug retry under concurrency | `ShopSlugRaceIT` |
| NFR: constant queries on `GET /seller/shop` | `SellerShopIT.readRunsConstantQueries` (`QueryCounter`) |
| Required test: secured endpoint, 401 | `SecuredEndpointsIT` |
| Required test: contended write path | `ShopCreateRaceIT`, `ShopNameRaceIT`, `ShopSlugRaceIT` |
| Architecture: new module and edges | `ModularityTest`, `TableOwnershipTest` |
