# Shop create picks its error code with a read, against the spec

- **Date/time found:** 2026-12-14 19:42 (+07:00)
- **Status:** resolved
- **Severity:** low
- **Module / feature:** shop / seller-shop ticket 03
- **Found by:** code-review Spec axis on `feat/seller-shop` (`7c96faa...HEAD`)
- **Fixed by:** `0b8f1c0` fix(shop): apply the seller-shop review fixes

## What
Spec (`.scratch/seller-shop/spec.md:156`): "The constraint name decides which error code is returned." `ShopService.answer` (`ShopService.java:76`) also calls `shops.existsByOwnerId(owner)` after a name or slug violation, to answer `SHOP_ALREADY_EXISTS`. The Javadoc's reason holds: Postgres reports only the first index it checks. But the spec does not record this.

## Root cause
The implementation found a case the spec missed, and fixed it in code without updating the spec.

## Fix
The spec's create rule now records the read made after the violation, and says that uniqueness stays with `uk_shops_owner_id`. Separately, the create now retries only on a `uk_shops_slug` violation, as the spec says. `violated()` reads Hibernate's `getConstraintName()` instead of searching the message text.

## Lesson
When the code has to depart from a spec rule, update the spec in the same commit.
