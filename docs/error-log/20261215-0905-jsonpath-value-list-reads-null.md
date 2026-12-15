# jsonPath(...).value(List.of(...)) reads the array as null

- **Date/time found:** 2026-12-15 09:05 (+07:00)
- **Date/time resolved:** 2026-12-15 09:08 (+07:00)
- **Status:** resolved
- **Severity:** low
- **Module / feature:** catalog / tests (Hamcrest removal)
- **Related issue / spec:** `.scratch/catalog-and-stock/spec.md`; review entry 20261215-0840-catalog-tests-use-hamcrest
- **Related commits:** `0998257` fix(catalog): apply the catalog-and-stock review fixes
- **Related branch / PR:** `feat/catalog-and-stock`

## What occurred
While replacing Hamcrest's `contains(...)` in the catalog tests, `jsonPath("$.content[*].name").value(contains("A", "B"))` was rewritten as `.value(List.of("A", "B"))`. Seven assertions in `SellerProductListIT` and `SellerProductIT` then failed.

## Evidence
- **Logs:** n/a
- **Failing test or command:** `./mvnw -Dit.test='SellerProductIT,SellerProductListIT,...' verify`: `SellerProductListIT.listsOwnProductsNewestFirst`: `JSON path "$.content[*].name" expected:<[Third, Second, First]> but was:<null>`. The same failure appeared in `sizeLimitAndSortWhitelist`, `filtersByStatusAndName` and `SellerProductIT.putReplacesEditableFields`.
- **Stack trace:** see above
- **Database state:** n/a
- **Request / response:** n/a
- **Screenshots / files:** n/a

## Root cause
Spring's `JsonPathExpectationsHelper.assertValue` reads the path as the expected value's class. `List.of(...)` is a JDK-internal immutable list class that the JSON provider cannot map, so the actual value came back as `null`.

## Risks it brings
None in production: test-only. A reader could take it for a wrong API response.

## How we solved it
Each array check became a `length()` check plus one `jsonPath("$.arr[i].field").value(...)` check per element, which keeps the order and the count.

## Code before
```java
.andExpect(jsonPath("$.content[*].name").value(List.of("Third", "Second", "First")))
```

## Code after
```java
.andExpect(jsonPath("$.content.length()").value(3))
.andExpect(jsonPath("$.content[0].name").value("Third"))
.andExpect(jsonPath("$.content[1].name").value("Second"))
.andExpect(jsonPath("$.content[2].name").value("First"))
```

## Prevention / lessons
Never pass a `List.of(...)` to `jsonPath(...).value(...)`. Assert the length and each index, or extract the body and use AssertJ.

## Verification
The five affected IT classes pass.
