# 20261223-2100 — `UuidV7` moved into `shared.id`, which only holds `TypedId`

- **Date/time found:** 2026-12-23 21:05 (+07:00)
- **Date/time resolved:** 2026-12-23 21:10 (+07:00)
- **Status:** resolved
- **Severity:** low
- **Module / feature:** shared / wishlist-and-follows ticket 02
- **Related issue / spec:** `.scratch/wishlist-and-follows/issues/02-wishlist.md`
- **Related commits:**
  - Introduced by: uncommitted (never committed)
  - Fixed by: the ticket 02 commit
- **Related branch / PR:** `feat/wishlist-and-follows`

## What occurred
`engagement` needs a UUIDv7 for its native `INSERT ... ON CONFLICT DO NOTHING`, and `UuidV7` was `internal` to `identity`. I moved it to `shared.id`. `./mvnw verify` failed in the architecture test.

```text
IdentityBoundariesTest.sharedIdHoldsOnlyTypedId:51 Architecture Violation - Rule 'classes that reside in a package
'com.trinhthanh.marketplace.shared.id' and not package-info should have simple name 'TypedId', because a typed ID lives
in the module that owns it (architecture.md#module-structure)' was violated (1 times)
```

## Evidence
- **Failing test or command:** `./mvnw -o verify`, `IdentityBoundariesTest.sharedIdHoldsOnlyTypedId`.
- Other sections: n/a (build-time check, no runtime effect).

## Root cause
I picked the package by its name (`id`) without reading the rule that keeps `shared.id` for `TypedId` alone.

## Risks it brings
None once fixed: the rule failed the build before any commit.

## How we solved it
Moved the class (and its test) to a new `shared.uuid` package, without touching the rule. Rejected: relaxing the rule, or using Hibernate's `UuidVersion7Strategy` from `engagement`, which would hide a second way of making keys.

## Code before
```java
// file: src/main/java/com/trinhthanh/marketplace/shared/id/UuidV7.java
package com.trinhthanh.marketplace.shared.id;
```

## Code after
```java
// file: src/main/java/com/trinhthanh/marketplace/shared/uuid/UuidV7.java
package com.trinhthanh.marketplace.shared.uuid;
```

## Prevention / lessons
Run `ArchitectureRulesTest` and `IdentityBoundariesTest` right after moving a class between packages.

## Verification
`./mvnw verify`: 293 unit tests green and every `*IT` green except the two storefront projection race ITs, which fail the same way on the ticket 01 commit without this change.
