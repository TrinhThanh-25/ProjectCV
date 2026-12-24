# 20261225-0120 — The Cart's field-set test was not updated when vouchers added fields

- **Date/time found:** 2026-12-25 01:20 (+07:00)
- **Date/time resolved:** 2026-12-25 01:25 (+07:00)
- **Status:** resolved
- **Severity:** low
- **Module / feature:** cart / vouchers ticket 05
- **Related issue / spec:** `.scratch/vouchers/issues/05-vouchers-in-the-cart.md`
- **Related commits:**
  - Introduced by: uncommitted work on ticket 05
  - Fixed by: the ticket 05 commit
- **Related branch / PR:** `feat/vouchers`

## What occurred
The full `./mvnw verify` failed on one test: `CartViewIT.responseHasNoPrivateFields` pins the exact field set of the Cart response (NFR 4). Ticket 05 added `platformVoucher`, `wallet`, `shopDiscountTotal`, `platformDiscount` and `subtotal` at the top level and `voucher` and `vouchers` per Shop, so the set no longer matched. Running only `CartVoucherIT` earlier hid it.

```text
CartViewIT.responseHasNoPrivateFields:185
expected: ["selectedQuantity", "shops", "selectedCount", "merchandiseTotal"]
 but was: ["shops", "selectedCount", "selectedQuantity", "merchandiseTotal", "platformVoucher", "wallet", ...]
```

## Evidence
- **Failing test or command:** `./mvnw verify`, 1283 tests, 1 failure, the one above. See the stack trace above.

## Root cause
The change touched the response shape and the author ran only the new IT, not the Cart ITs that pin that shape.

## Risks it brings
Low: the build caught it. The risk was a red gate, and a temptation to loosen the test.

## How we solved it
Added the new fields to the two expected sets. The test still fails on any unexpected field, so NFR 4 (no SKU, stock, Seller or status field) still holds. Nothing was deleted or weakened.

## Code before
```java
.isEqualTo(Set.of("shops", "selectedCount", "selectedQuantity", "merchandiseTotal"));
```

## Code after
```java
.isEqualTo(Set.of("shops", "selectedCount", "selectedQuantity", "merchandiseTotal",
        "platformVoucher", "wallet", "shopDiscountTotal", "platformDiscount", "subtotal"));
```

## Prevention / lessons
After changing a response, run the module's ITs (`-Dit.test='Cart*IT'`), not only the new one.

## Verification
`./mvnw -Dit.test='CartViewIT,CartVoucherIT' verify` green (24 tests). The rest of the full run passed.
