# 02: Shop vouchers

**What to build:** a Seller creates, lists, views, edits and deactivates vouchers for their own Shop, under the same rules as platform vouchers. Codes are unique per Shop. Another Shop's vouchers look exactly like ones that don't exist.

Covers stories 10–12 (P1).

**Blocked by:** 01 (Platform vouchers).

**Status:** ready-for-agent

Spec: [Vouchers](../spec.md) (Endpoints, Schema: `vouchers`, Error codes)

- [ ] **Endpoints under `/api/v1/seller/vouchers`:** `POST`, `GET`, `GET {id}`, `PATCH {id}` and `POST {id}/deactivate`.
  - They reuse 01's validation, statuses and edit rules.
  - The vouchers are `kind = SHOP`, with no `platform_kind`.
- [ ] **The caller's Shop:** resolved through `ShopApi` from the principal, never from the request. A Seller with no Shop: 404 `SHOP_NOT_FOUND`.
- [ ] **Codes:** unique per Shop through the `(shop_id, code)` partial index. The same code in another Shop is allowed.
- [ ] **Another Shop's voucher:** the same 404 `PROMOTION_VOUCHER_NOT_FOUND` body as an unknown id, for read, edit and deactivate.
- [ ] **Optional `Idempotency-Key`** on create.
- [ ] **Security:** `/api/v1/seller/vouchers/**` needs `SELLER`.
- [ ] **OpenAPI:** the committed spec is regenerated.

**Contended writes:** none new. The code race is the same index as 01's (`VoucherCodeRaceIT` gains a shop case).

| Requirement | Test |
|---|---|
| Story 10 | `SellerVoucherIT.createsShopVoucher`, `SellerVoucherIT.sameCodeInAnotherShopIsAllowed`, `SellerVoucherIT.duplicateCodeInShopIs409` |
| Story 11 | `SellerVoucherIT.listsOwnNewestFirst`, `SellerVoucherIT.editsAndDeactivates` |
| Story 12, NFR 2 / Required test: ownership rule | `SellerVoucherIT.otherShopsVoucherIs404` (read, edit, deactivate; body equal to unknown id) |
| NFR 1 / Required test: secured endpoint | `SecuredEndpointsIT` (automatic), `SellerVoucherIT.nonSellerIs403`, `SellerVoucherIT.sellerWithoutShopIs404` |
| NFR 9 / Required test: idempotent endpoint replay | `VoucherIdempotencyIT.sellerCreateReplays` |
| Required test: contended write | `VoucherCodeRaceIT.oneShopCodeTwiceCreatesOnce` |
