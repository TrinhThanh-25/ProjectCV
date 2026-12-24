# 03: Public voucher lists

**What to build:** anyone, signed in or not, can see the active global platform vouchers and a Shop's active vouchers, soonest-ending first, and can switch either list to upcoming vouchers.

Covers stories 13–15 (P1).

**Blocked by:** 02 (Shop vouchers).

**Status:** ready-for-agent

Spec: [Vouchers](../spec.md) (Endpoints)

- [ ] **`GET /api/v1/vouchers?availability=&page=&size=`:** global platform vouchers only, never code-only ones, and never deactivated ones.
  - `availability=active` (the default) or `upcoming`.
  - Ordered by `validUntil` ascending.
- [ ] **`GET /api/v1/shops/{slug}/vouchers?availability=&page=&size=`:** the same rules for one Shop. A Shop that isn't publicly visible answers the same 404 as its Shop page.
- [ ] **Public fields:** the responses carry the code, title, discount terms and window, never `usedCount` or `usageLimit`.
- [ ] **Security:** both endpoints are public in the security configuration.
- [ ] **OpenAPI:** the committed spec is regenerated.

**Contended writes:** none.

| Requirement | Test |
|---|---|
| Story 13 | `PublicVoucherListIT.listsOnlyActiveGlobal` (upcoming, code-only and deactivated absent; ascending `validUntil`) |
| Story 14 | `PublicVoucherListIT.listsShopVouchers`, `PublicVoucherListIT.hiddenShopIs404` |
| Story 15 | `PublicVoucherListIT.upcomingFilter` (both lists, `TestClock`) |
| NFR 1 | `PublicVoucherListIT.anonymousCanRead` |
| NFR 3 | `PublicVoucherListIT.fieldSetHasNoUsage` |
| NFR 5 / Required test: paginated endpoint | `PublicVoucherListIT.pageSizeIsCapped` |
| NFR 10 / Required test: heavy read endpoint | `PublicVoucherListIT.fixedQueryCount` (`QueryCounter`) |
