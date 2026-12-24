# 03: Public voucher lists

**What to build:** anyone, signed in or not, can see the active global platform vouchers and a Shop's active vouchers, soonest-ending first, and can switch either list to upcoming vouchers.

Covers stories 13–15 (P1).

**Blocked by:** 02 (Shop vouchers).

**Status:** ready-for-agent

Spec: [Vouchers](../spec.md) (Endpoints)

- [ ] **`ShopApi.publicShop(Slug)`** in `shop`: returns the `ShopId` of an `ACTIVE` Shop with that Slug. Otherwise it throws `ResourceNotFoundException` with `SHOP_NOT_FOUND`, the same way `sellerShop` does. It is one query, and its Javadoc names the Shop page's rule.
- [ ] **`GET /api/v1/vouchers?availability=&cursor=&size=`:** global platform vouchers only, never code-only ones, and never deactivated ones.
  - `availability=active` (the default) or `upcoming`.
  - Ordered by `validUntil` ascending.
- [ ] **`GET /api/v1/shops/{slug}/vouchers?availability=&cursor=&size=`:** the same rules for one Shop. An unknown Slug and an inactive Shop's Slug answer the same 404 `SHOP_NOT_FOUND` body, through `publicShop`.
- [ ] **Keyset paging** (api.md § Pagination, ticket-review F-05): `content` plus `nextCursor`, ordered by `(validUntil, id)`, with an opaque cursor. An undecodable cursor gets 400 `VALIDATION_FAILED`. `size` defaults to 20, at most 100.
- [ ] **Public fields:** the responses carry the code, title, discount terms and window, never `usedCount` or `usageLimit`.
- [ ] **Security:** `/api/v1/vouchers` and `/api/v1/shops/*/vouchers` join the public `GET` matchers of the platform security configuration (today `/api/v1/shops/*` alone doesn't match), and `SecuredEndpointsIT`'s list of public endpoints (testing.md).
- [ ] **Documents:** architecture.md's `shop` row names `publicShop`.
- [ ] **OpenAPI:** the committed spec is regenerated.

**Contended writes:** none.

| Requirement | Test |
|---|---|
| Story 13 | `PublicVoucherListIT.listsOnlyActiveGlobal` (upcoming, code-only and deactivated absent; ascending `validUntil`) |
| Story 14 | `PublicVoucherListIT.listsShopVouchers` |
| Story 14 / Required test: ownership rule (unknown and hidden answer alike, api.md § URL space) | `PublicVoucherListIT.unknownAndInactiveSlugAnswerAlike` |
| Story 15 | `PublicVoucherListIT.upcomingFilter` (both lists, `TestClock`) |
| NFR 1 | `PublicVoucherListIT.anonymousCanRead` |
| NFR 3 | `PublicVoucherListIT.fieldSetHasNoUsage` |
| NFR 5 / Required test: paginated endpoint | `PublicVoucherListIT.pageSizeIsCapped`, `PublicVoucherListIT.cursorWalksAllPages`, `PublicVoucherListIT.badCursorIs400` |
| NFR 1: public endpoints registered | `SecuredEndpointsIT` (automatic, with the two paths on its public list) |
| NFR 10 / Required test: heavy read endpoint | `PublicVoucherListIT.fixedQueryCount` (`QueryCounter`) |
