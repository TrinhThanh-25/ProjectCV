# 08: Auto-completion

**What to build:** the platform completes a shipped Order on its own 7 days after Shipping when the Buyer hasn't confirmed receipt, exactly as Confirm receipt would: the COD line is collected and `OrderCompletedEvent` is published.

Covers story 31 (P2).

**Blocked by:** 06 (Confirm receipt).

**Status:** ready-for-agent

Spec: [Order lifecycle](../spec.md) (Jobs, Non-Functional Requirements 6 and 8)

- [ ] **Property:** `marketplace.order.auto-complete-after`, a `Duration`, default `P7D`.
- [ ] **Job in `order`:**
  - `@Scheduled` hourly under ShedLock.
  - In one short transaction it claims up to 100 `SHIPPED` Orders with `shipped_at` at or before now − the property, using `FOR UPDATE SKIP LOCKED` and the `(status, shipped_at)` index.
  - Each claimed Order then completes in its own transaction through 06's transition. A failure is logged and the next Order goes on.
  - The time comes from the injected `Clock`.
- [ ] **Migration:** the `(status, shipped_at)` index on `orders`, if 01 didn't add it.

**Contended writes:** the job racing a Buyer's confirm receipt on one Order (the status guard): `AutoCompletionRaceIT`.

| Requirement | Test |
|---|---|
| Story 31 / NFR 6 | `AutoCompletionIT.completesAfterSevenDays` (`TestClock` + 7 days 1 minute, line `PAID`, event published), `AutoCompletionIT.leavesYoungerOrdersShipped` (7 days − 1 minute) |
| Batch of 100 | `AutoCompletionIT.claimsAtMostOneHundredPerRun` |
| NFR 8 / Required test: contended write | `AutoCompletionRaceIT.jobRacingConfirmReceiptCompletesOnce` (one event) |
