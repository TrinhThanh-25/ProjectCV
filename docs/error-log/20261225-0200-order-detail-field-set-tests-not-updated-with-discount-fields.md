# 20261225-0200 — The Order detail field-set tests were not updated when vouchers added fields

- **Date/time found:** 2026-12-25 02:00 (+07:00)
- **Date/time resolved:** 2026-12-25 02:05 (+07:00)
- **Status:** resolved
- **Severity:** low
- **Module / feature:** order / vouchers ticket 06
- **Related issue / spec:** `.scratch/vouchers/issues/06-checkout-redeems.md`
- **Related commits:**
  - Introduced by: uncommitted work on ticket 06
  - Fixed by: the ticket 06 commit
- **Related branch / PR:** `feat/vouchers`

## What occurred
The full `./mvnw verify` failed on two tests that pin the exact key set of the Order detail: `BuyerOrderDetailIT.detailHasEveryField` and `SellerOrderDetailIT.detailHasRecipientCopy`. Ticket 06 added `shopDiscount`, `platformDiscount`, `shopVoucherCode` and `platformVoucherCode` to the detail. Running only the new ITs earlier hid it. It is the same slip as error 20261225-0120.

```text
BuyerOrderDetailIT.detailHasEveryField:74
SellerOrderDetailIT.detailHasRecipientCopy:69
Tests run: 1302, Failures: 2
```

## Evidence
- **Failing test or command:** `./mvnw verify`, 1302 tests, 2 failures, the two above.

## Root cause
The author ran the new and the voucher ITs, not the module's other ITs that pin a response shape.

## Risks it brings
Low: the build caught it. The risk was a red gate and a temptation to loosen the tests.

## How we solved it
Added the four fields to both expected sets. The tests still fail on any unexpected field. Nothing was deleted or weakened.

## Code before
```java
"shippingFee", "payableTotal",
```

## Code after
```java
"shippingFee", "shopDiscount", "platformDiscount", "shopVoucherCode", "platformVoucherCode", "payableTotal",
```

## Prevention / lessons
After changing a response, run every IT of the module (`-Dit.test='*Order*IT'`), or the full `verify`, before reporting done.

## Verification
`./mvnw verify` green (see the ticket 06 commit).
