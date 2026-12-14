# SpotBugs fails the build: ShopService throws a value typed RuntimeException

- **Date/time found:** 2026-12-14 20:05 (+07:00)
- **Date/time resolved:** 2026-12-14 20:10 (+07:00)
- **Status:** resolved
- **Severity:** low
- **Module / feature:** shop / seller-shop review fixes
- **Related issue / spec:** `.scratch/seller-shop/issues/03-create-and-read-my-shop.md`
- **Related commits:**
  - Introduced by: none committed (an intermediate edit of the review fix)
  - Fixed by: `0b8f1c0` fix(shop): apply the seller-shop review fixes
- **Related branch / PR:** `feat/seller-shop`

## What occurred
The review asked for `ShopService.answer()` to return its exception instead of throwing it inside. Its return type became `RuntimeException`, so it could also hand back the unknown violation. `./mvnw verify` then failed in SpotBugs.

```text
[ERROR] Low: Method intentionally throws RuntimeException. [com.trinhthanh.marketplace.shop.internal.service.ShopService] At ShopService.java:[line 37] THROWS_METHOD_THROWS_RUNTIMEEXCEPTION
[ERROR] Failed to execute goal com.github.spotbugs:spotbugs-maven-plugin:4.10.5.0:check (default) on project marketplace: failed with 2 bugs and 0 errors
```

## Evidence
- **Logs:** n/a
- **Failing test or command:** `./mvnw -Dit.test=OpenApiDriftIT -Dopenapi.update=true verify`, with the output above
- **Stack trace:** n/a
- **Database state:** n/a
- **Request / response:** n/a
- **Screenshots / files:** n/a

## Root cause
`DomainException` and `DataIntegrityViolationException` share only `RuntimeException`. The return type had to widen to it, and `throw answer(...)` then threw a value whose static type is `RuntimeException`, which SpotBugs forbids.

## Risks it brings
None at runtime. The build gate was red.

## How we solved it
`answer()` returns `Optional<DomainException>`, and the caller does `throw answer(ex, owner).orElseThrow(() -> ex)`. Each value thrown keeps its own type. A SpotBugs exclusion was rejected: the rule is right.

## Code before
```java
// file: src/main/java/com/trinhthanh/marketplace/shop/internal/service/ShopService.java
throw answer(first, owner);
private RuntimeException answer(DataIntegrityViolationException ex, UserId owner) { ... return ex; }
```

## Code after
```java
// file: src/main/java/com/trinhthanh/marketplace/shop/internal/service/ShopService.java
throw answer(first, owner).orElseThrow(() -> first);
private Optional<DomainException> answer(DataIntegrityViolationException ex, UserId owner) { ... return Optional.empty(); }
```

## Prevention / lessons
A method that maps an exception returns the mapped type. An unmapped case comes back as an empty `Optional`, not as a wider type.

## Verification
`./mvnw verify` green (see the seller-shop review fixes).
