# Shop tests assert less than spec stories 7/8/12, 11 and 19 require

- **Date/time found:** 2026-12-14 19:42 (+07:00)
- **Status:** resolved
- **Severity:** low
- **Module / feature:** shop / seller-shop tickets 03, 04
- **Found by:** code-review Spec axis on `feat/seller-shop` (`7c96faa...HEAD`)
- **Fixed by:** `0b8f1c0` fix(shop): apply the seller-shop review fixes

## What
- Story 11: "Each invalid field returns 400 `VALIDATION_FAILED` on `POST` and on `PUT`, and nothing is stored." The `PUT` case is a blank name only, with no `code` or no-store assertion (`ShopProfileIT.java:83`). The boundaries are tested on `POST` only.
- Story 19: "`logo.urls` equals `ImageUrls.of(id)`". `ShopProfileIT` asserts only `logo.id`/`banner.id`.
- Stories 7, 8, 12: "The next `GET` returns the same body." `SellerShopIT.java:80-83` compares only `slug` and `status`.

## Root cause
The tests were named in the requirements → tests table, but their assertions were not checked against each story's full wording.

## Fix
`ShopProfileIT.invalidInputIsRejectedOnPut` now checks every boundary on `PUT`, with the `code` and an unchanged `GET` body. Both ITs assert `logo.urls`/`banner.urls` against `ImageUrls.of(id)`. `SellerShopIT.createsAndReadsShop` compares the whole `GET` body with the `POST` body. `SellerRegistrationIT` asserts `expiresIn`.

## Lesson
For each row in the requirements → tests table, check that the test's assertions cover every clause of the story.
