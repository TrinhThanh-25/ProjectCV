# 04: Voucher wallet and Claim

**What to build:** a Buyer sees their Voucher wallet (every active or upcoming global voucher plus the code-only ones they claimed) and Claims a code-only voucher by entering its code. A repeated Claim just succeeds. Wrong codes look like codes that don't exist. Claims are rate-limited.

Covers stories 16–21 (P1). Redemptions don't exist until 06, so this ticket's wallet filters out redeemed vouchers through a query that 06's table makes non-empty. Test that filter in 06.

**Blocked by:** 01 (Platform vouchers). It can run in parallel with 02 and 03.

**Status:** ready-for-agent

Spec: [Vouchers](../spec.md) (Endpoints, Schema: `voucher_claims`, NFR 3, NFR 4)

- [ ] **Migration:** creates `voucher_claims(id, voucher_id, user_id, created_at, updated_at)`, unique `(voucher_id, user_id)`, with an index on `user_id` (spec Schema).
- [ ] **`GET /api/v1/me/voucher-wallet`:** active and upcoming global vouchers, plus claimed code-only ones.
  - Excludes deactivated and expired vouchers, and redeemed ones once 06 adds Redemptions.
  - Ordered by `validUntil` ascending, unpaged.
- [ ] **`POST /api/v1/me/voucher-wallet/claims {code}`:** the code is uppercased, then matched against code-only platform vouchers only.
  - Found and active or upcoming: insert `ON CONFLICT DO NOTHING`, then 201 with the voucher for a new Claim, or 200 for a repeat. No `Idempotency-Key` (spec NFR 9).
  - Expired or deactivated: 422 `PROMOTION_VOUCHER_NOT_ACTIVE`.
  - Anything else: 404 `PROMOTION_VOUCHER_NOT_FOUND`, the same body every time.
- [ ] **Rate limit:** 10 Claim attempts per User per 15 minutes through `RateLimitApi`, success and failure alike, then 429 with `Retry-After`.
- [ ] **Logging:** the entered codes are never logged.
- [ ] **Documents:**
  - security.md: the abuse-protection table gains the Claim limit.
  - open-decisions.md: OD-05 notes Claim as resolved.
  - persistence.md: the ownership map gains `voucher_claims`.
- [ ] **OpenAPI:** the committed spec is regenerated.

**Contended writes:** parallel Claims of one voucher by one Buyer leave one row. One call answers 201 and the rest 200 (`VoucherClaimRaceIT`).

| Requirement | Test |
|---|---|
| Story 16 | `VoucherWalletIT.globalPlusClaimed` (deactivated, expired and other Buyers' Claims absent) |
| Story 17 | `VoucherClaimIT.claimAddsToWallet` (lower-case code accepted) |
| Story 18 | `VoucherClaimIT.repeatClaimIsNoOp` |
| Story 19, NFR 3 | `VoucherClaimIT.wrongCodesLookAlike` (unknown, shop code, global code: equal bodies) |
| Story 20 | `VoucherClaimIT.expiredOrDeactivatedIs422`, `VoucherClaimIT.upcomingCanBeClaimed` |
| Story 21, NFR 4 | `VoucherClaimRateLimitIT.eleventhAttemptIs429` |
| NFR 1 / Required test: secured endpoint | `SecuredEndpointsIT` (automatic) |
| NFR 10 / Required test: heavy read endpoint | `VoucherWalletIT.fixedQueryCount` (`QueryCounter`) |
| Required test: contended write | `VoucherClaimRaceIT.parallelClaimsLeaveOneRow` |
