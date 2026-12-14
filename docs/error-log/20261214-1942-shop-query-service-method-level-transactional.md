# ShopQueryService puts readOnly @Transactional on each method, not on the class

- **Date/time found:** 2026-12-14 19:42 (+07:00)
- **Status:** resolved
- **Severity:** low
- **Module / feature:** shop / seller-shop tickets 03, 05
- **Found by:** code-review Standards axis on `feat/seller-shop` (`7c96faa...HEAD`)
- **Fixed by:** `0b8f1c0` fix(shop): apply the seller-shop review fixes

## What
transactions.md#boundaries: "A `*QueryService` is annotated `@Transactional(readOnly = true)` at class level". `ShopQueryService.java:31,40,53` annotates each method instead, so a method added later starts with no transaction.

## Root cause
A *(review)* rule with no check, missed when the class was written.

## Fix
The user decided that method-level `@Transactional(readOnly = true)` is fine. transactions.md now says every public method of a `*QueryService` runs read-only, with the annotation on the class or on each method. The code was not changed.

## Lesson
Check the (review) rules in transactions.md for every new `*QueryService`.
