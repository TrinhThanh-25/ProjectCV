# 20261225-0140 — A public exception class broke the architecture rule on named interfaces

- **Date/time found:** 2026-12-25 01:32 (+07:00)
- **Date/time resolved:** 2026-12-25 01:36 (+07:00)
- **Status:** resolved
- **Severity:** low
- **Module / feature:** promotion / vouchers ticket 06
- **Related issue / spec:** `.scratch/vouchers/issues/06-checkout-redeems.md`
- **Related commits:**
  - Introduced by: uncommitted work on ticket 06
  - Fixed by: the ticket 06 commit
- **Related branch / PR:** `feat/vouchers`

## What occurred
`PromotionApi.redeem` needed to tell `order` which voucher it refused. A new `VoucherRefusedException` in `promotion.exception` did that, but `ArchitectureRulesTest.publicTypesLiveInTheirNamedInterface` allows only `*ErrorCode` enums in an `exception` folder, so the build failed.

```text
com.trinhthanh.marketplace.promotion.exception.VoucherRefusedException is not in the named-interface folder for its kind
```

## Evidence
- **Failing test or command:** `./mvnw -Dit.test=CheckoutVoucherIT verify` stopped in the unit tests: `ArchitectureRulesTest`, 306 tests, 1 failure.

## Root cause
The author added a public type without checking which kinds each named-interface folder allows (architecture.md#module-structure).

## Risks it brings
Low: the build caught it before any code merged.

## How we solved it
Removed the class. `redeem` throws a plain `DomainException` with the `PROMOTION_*` code and the refused voucher in its `voucherId` property, and `CheckoutService` maps it to `ORDER_VOUCHER_INELIGIBLE`.

## Code before
```java
throw new VoucherRefusedException(voucherId, PromotionErrorCode.PROMOTION_USAGE_EXHAUSTED);
```

## Code after
```java
throw new DomainException(reason, reason.description(), Map.of(), Map.of("voucherId", voucherId));
```

## Prevention / lessons
Before adding a public type to a module, read the folder rule in `ArchitectureRulesTest`. Carry extra facts of a refusal in `DomainException.properties()`.

## Verification
`ArchitectureRulesTest` green, and `CheckoutVoucherIT` (9 tests) green.
