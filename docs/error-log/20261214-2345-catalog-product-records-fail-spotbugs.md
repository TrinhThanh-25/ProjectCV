# 20261214-2345 — The new Product records and create log line failed SpotBugs

- **Date/time found:** 2026-12-14 23:40 (+07:00)
- **Date/time resolved:** 2026-12-14 23:50 (+07:00)
- **Status:** resolved
- **Severity:** low
- **Module / feature:** catalog / create, edit and read Products
- **Related issue / spec:** `.scratch/catalog-and-stock/issues/02-create-edit-and-read-products.md`
- **Related commits:**
  - Introduced by: 4602388 feat(catalog): create, edit and read a Seller's Products
  - Fixed by: 4602388 (same commit)
- **Related branch / PR:** feat/catalog-and-stock

## What occurred
`./mvnw verify` passed all new tests, then failed at the SpotBugs check with 12 bugs. A first run had also failed to compile the tests: `-Werror` rejected the deprecated `isUnprocessableEntity()`.

```text
[ERROR] Medium: ...ProductDetails.imageIds() may expose internal representation by returning ProductDetails.imageIds EI_EXPOSE_REP
[ERROR] Low: ...Logger.info(String,Object,Object) might be used to include CRLF characters into log messages CRLF_INJECTION_LOGS
[ERROR] Failed to execute goal com.github.spotbugs:spotbugs-maven-plugin:4.10.5.0:check (default) on project marketplace: failed with 12 bugs and 0 errors
```

## Evidence
- **Failing command:** `./mvnw -Dit.test='SellerProductIT,SellerProductListIT' verify`: 12 tests green, SpotBugs failed. A second run flagged `ProductRequest.imageIds()` once the other records were copied.

## Root cause
Records holding a `List` expose it (EI_EXPOSE_REP and EI_EXPOSE_REP2) unless the compact constructor copies it. The create log line logs two UUIDs, which SpotBugs reports as possible CRLF injection until an exclusion says why it is safe.

## Risks it brings
None at runtime: the lists were never mutated. The build was blocked.

## How we solved it
`List.copyOf` in the compact constructors of `ProductDetails`, `ProductView`, `ProductRequest` and `ProductDetailResponse`. A `CRLF_INJECTION_LOGS` exclusion for `ProductService.create`, worded like the existing UUID ones. The test uses `isUnprocessableContent()`.

## Code before
```java
public record ProductDetails(String name, @Nullable String description, UUID categoryId, List<UUID> imageIds) {}
```

## Code after
```java
public record ProductDetails(String name, @Nullable String description, UUID categoryId, List<UUID> imageIds) {

    public ProductDetails {
        imageIds = List.copyOf(imageIds);
    }
}
```

## Prevention / lessons
Copy a `List` in the compact constructor of every new record that holds one, as `OffsetPage` does.

## Verification
`./mvnw verify` green: 282 unit tests, 487 in total, SpotBugs clean.
