# 01: Platform vouchers

**What to build:** an Admin creates global and code-only platform vouchers, lists them newest first with how often each was used, opens one, edits its terms, and deactivates it. Codes are stored uppercase and are unique among platform vouchers. `promotion` is born with this ticket.

Covers stories 1–7 and 9 (P1). Story 8 (terms locked after the first Redemption) moves to ticket 06, the first point where a Redemption can exist.

**Blocked by:** None (can start immediately). Order-lifecycle is merged.

**Status:** ready-for-agent

Spec: [Vouchers](../spec.md) (Modules and edges, Endpoints, Schema: `vouchers`, Error codes)

- [ ] **`promotion` module:** a `package-info` declaring the edges `shared`, `platform`, `shop::api`, `shop::id`, `identity::api` and `identity::id` (ADR-0037). An empty `PromotionApi` is fine until ticket 04.
- [ ] **Migration:** creates the `vouchers` table with the spec's checks, its two partial unique indexes and its list indexes.
- [ ] **`POST /api/v1/admin/platform-vouchers`:** 201.
  - `kind` is `GLOBAL` or `CODE_ONLY`.
  - The code is uppercased, then must match `[A-Z0-9]{4,20}`.
  - Every term is validated per NFR 5: 400 with `errors[]`.
  - A code already taken: 409 `PROMOTION_CODE_TAKEN`.
  - Takes an optional `Idempotency-Key`.
- [ ] **`GET /api/v1/admin/platform-vouchers?page=&size=`:** an offset page, newest first. Each entry has `usedCount` and a status (`UPCOMING`, `ACTIVE`, `EXPIRED`, `DEACTIVATED`) derived from the injected `Clock`.
- [ ] **`GET /api/v1/admin/platform-vouchers/{id}`:** the detail. An unknown id: 404 `PROMOTION_VOUCHER_NOT_FOUND`.
- [ ] **`PUT /api/v1/admin/platform-vouchers/{id}`:** takes every editable field and edits any term while `usedCount` is 0. A repeat with the same body answers the same 200, with no key (spec NFR 9).
  - A deactivated voucher: 409 `PROMOTION_VOUCHER_DEACTIVATED`.
  - Uses optimistic locking (`version`).
- [ ] **`POST /api/v1/admin/platform-vouchers/{id}/deactivate`:** 204, and 204 again on a repeat.
- [ ] **Error codes:** a `promotion` `ErrorCode` enum with the codes this ticket throws.
- [ ] **Security:** `/api/v1/admin/platform-vouchers/**` needs `ADMIN`.
- [ ] **Test support:** a new `VoucherSupport` creates vouchers over HTTP.
- [ ] **Documents:**
  - concurrency.md § Duplicate delivery: a naturally idempotent `PUT`, `DELETE` or state action added from now on takes no `Idempotency-Key`. The endpoints the standard already lists keep their optional key (F-02, user decision 2026-12-24).
  - concurrency.md § Idempotent requests: the list of optional-key endpoints gains voucher create (Admin and Seller).
  - architecture.md: the `promotion` row becomes `built`, with its edges.
  - persistence.md: the ownership map gains `vouchers`.
- [ ] **OpenAPI:** the committed spec is regenerated.

**Contended writes:** two creates of one code. One answers 201 and the other 409, through the unique index (`VoucherCodeRaceIT`).

| Requirement | Test |
|---|---|
| Story 1 | `AdminVoucherIT.createsGlobalVoucher` (code uppercased, `usedCount` 0) |
| Story 2 | `AdminVoucherIT.createsCodeOnlyVoucher` |
| Story 3, NFR 5 | `AdminVoucherIT.invalidTermsAre400` (parameterised over each bad field) |
| Story 4 | `AdminVoucherIT.duplicateCodeIs409` (case-insensitive) |
| Story 5 | `AdminVoucherIT.listsNewestFirstWithStatus` (`TestClock` for each status) |
| Story 6 | `AdminVoucherIT.detail`, `AdminVoucherIT.unknownIdIs404` |
| Story 7 | `AdminVoucherIT.editsUnusedVoucher`, `AdminVoucherIT.repeatedEditIsSame` |
| Story 9 | `AdminVoucherIT.deactivateIsRepeatable`, `AdminVoucherIT.editDeactivatedIs409` |
| NFR 1 / Required test: secured endpoint | `SecuredEndpointsIT` (automatic), `AdminVoucherIT.nonAdminIs403` |
| NFR 5 / Required test: paginated endpoint | `AdminVoucherIT.pageSizeIsCapped` |
| NFR 9 / Required test: idempotent endpoint replay | `VoucherIdempotencyIT.adminCreateReplays`, `VoucherIdempotencyIT.payloadMismatchIs422` |
| Required test: contended write | `VoucherCodeRaceIT.oneCodeTwiceCreatesOnce` |
| Modules and layers | `ModularityTest`, `ArchitectureRulesTest` (automatic) |
