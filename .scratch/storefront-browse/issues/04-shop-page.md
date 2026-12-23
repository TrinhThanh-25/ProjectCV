# 04: Shop page

**What to build:** anyone can open a visible Shop's page by its Slug, with its profile, joined date and active product count. A deactivated Shop, a Shop with no active Product, or an unknown Slug answers not found. Covers stories 8 and 9 (P1).

**Blocked by:** 02 (the Shop and Product projections)

**Status:** ready-for-agent

Spec: [Storefront browse](../spec.md) (Storefront rules, API contract)

- [ ] `GET /api/v1/shops/{slug}` (public) returns `ShopPageResponse`. `activeProductCount` counts the Shop's `ACTIVE` Product rows through the `(shop_id, status)` index.
- [ ] Not visible or unknown: 404 `STOREFRONT_SHOP_NOT_FOUND`, the same body for both.
- [ ] The API filter chain makes the endpoint `permitAll`, security.md's public reads list it, and `SecuredEndpointsIT`'s public list gains it.
- [ ] The committed OpenAPI spec is regenerated.

**Contended writes:** none (a read)

| Requirement | Test |
|---|---|
| Story 8 | `ShopPageIT.visibleShopIsShown` (two active and one hidden Product → `activeProductCount: 2`) |
| Story 9 | `ShopPageIT.shopWithoutActiveProductIs404`, `…deactivatedShopIs404`, `…unknownSlugIs404`; publishing the first Product makes it 200 |
| NFR 2, 3 | `ShopPageIT.unknownAndHiddenAnswerAlike`, `ShopPageIT.responseHasNoPrivateFields` |
| Shop edits are shown | `ShopPageIT.profileEditIsShown` |
| Required test: heavy read endpoint (NFR 7) | `ShopPageIT.queryCountIsFixed` |
| NFR 1 / Required test: secured endpoint | `SecuredEndpointsIT` (public list) |
