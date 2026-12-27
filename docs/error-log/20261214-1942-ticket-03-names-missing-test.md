# Ticket 03 names a test that does not exist

- **Date/time found:** 2026-12-14 19:42 (+07:00)
- **Status:** resolved
- **Severity:** low
- **Module / feature:** shop / seller-shop ticket 03
- **Found by:** code-review Spec axis on `feat/seller-shop` (`7c96faa...HEAD`)
- **Fixed by:** `0b8f1c0` fix(shop): apply the seller-shop review fixes

## What
`.scratch/seller-shop/issues/03-create-and-read-my-shop.md:39` maps story 11 to `SellerShopIT.invalidInputIs400`. The test is `invalidInputIsRejectedAtEachBoundary` (`SellerShopIT.java:161`).

## Root cause
The test was renamed during implementation, and the ticket was not updated.

## Fix
The ticket's story 11 row now names `SellerShopIT.invalidInputIsRejectedAtEachBoundary` and `ShopProfileIT.invalidInputIsRejectedOnPut`.

## Lesson
After implementing, grep each test name in the requirements → tests table.
