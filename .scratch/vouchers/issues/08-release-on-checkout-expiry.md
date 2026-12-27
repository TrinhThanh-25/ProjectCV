# 08: Release on Checkout expiry

**What to build:** when an unpaid MoMo Checkout expires, every voucher it used is released (its shop vouchers and its platform voucher), so a failed payment costs the Buyer nothing.

Covers story 40 (P1).

**Blocked by:** 07 (Release on Cancellation, for the release methods), and the Checkout expiry job built by `momo-payment` (step 14).

**Status:** ready-for-agent

Spec: [Vouchers](../spec.md) (Checkout and release flow)

- [ ] **Checkout expiry:** inside the expiry job's transaction, **before** Reservations are released, following the lock order (spec F-04):
  1. `releasePlatform` for every expired Checkout that has a platform voucher, ordered by voucher id.
  2. `releaseShop` for every expired Order that used a shop voucher, ordered by voucher id.
- [ ] **Logging:** the release log line gives `cause` = expiry.
- [ ] **Documents:** transactions.md's Checkout section names the voucher release in the expiry job.

**Contended writes:** none new. The job runs under ShedLock, and the releases are the guarded ones from 07 (`VoucherReleaseRaceIT`).

| Requirement | Test |
|---|---|
| Story 40 | `VoucherReleaseIT.expiryReleasesBothVouchers` (job called directly, `TestClock` past the timeout; both `usedCount` −1; both usable again) |
| NFR 8 | `VoucherReleaseIT.releaseCommitsWithExpiry` |
