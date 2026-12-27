# Race tests shared one mutable MockHttpServletRequestBuilder between threads

- **Date/time found:** 2026-12-20 17:05 (+07:00)
- **Date/time resolved:** 2026-12-20 17:45 (+07:00)
- **Status:** resolved
- **Severity:** low
- **Module / feature:** catalog / option create race test (`CatalogConcurrencyRaceIT`), identity / email change idempotency test
- **Related issue / spec:** `.scratch/architecture-review/` (seen while verifying tickets 07 and 09)
- **Related commits:**
  - Introduced by: the original `optionCreatesOfOneName` and `parallelSameKeyIssuesOnce` tests
  - Fixed by: the commit that adds this entry
- **Related branch / PR:** `docs/idempotency-rules`

## What occurred
`CatalogConcurrencyRaceIT.optionCreatesOfOneName` threw `ConcurrentModificationException` in two separate full `./mvnw verify` runs (940 tests, 1 error each). Run alone, the class passed all 25 tests.

```text
java.util.ConcurrentModificationException (thrown from the racing task inside mvc.perform)
```

## Evidence
- **Failing test or command:** full `./mvnw verify`, twice (tickets 07 and 09). The failing run's report was overwritten by a later passing run, so the trace was not kept.
- **Stack trace:** not captured; the cause was found by reading the test (see below).
- **Database state / request:** n/a.

## Root cause
Test flaw, not production code. `RaceSupport.raceAll(3, call(optionRequest(...)))` built one `MockHttpServletRequestBuilder` and ran it from three threads at once. The builder is mutable (`perform` merges parameters, attributes and headers into its own maps), so concurrent `perform` calls can corrupt or iterate those maps mid-change. The same shape was in `EmailChangeIdempotencyIT.parallelSameKeyIssuesOnce`. Every other `raceAll(n, ...)` caller builds its request inside the lambda.

## Risks it brings
A flaky red build (rarely), which trains people to ignore a real race failure. No production risk: the option name check and Product row lock were not involved.

## How we solved it
Each thread builds its own request inside the task lambda. The test keeps its assertions. Not reproduced on demand (rare timing); the fix removes the shared mutable state.

## Code before
```java
// file: CatalogConcurrencyRaceIT.java
RaceSupport.raceAll(3, call(optionRequest(seller, product, CatalogSupport.optionBody("Size", "a", "b"))));
```

## Code after
```java
RaceSupport.raceAll(3, () -> result(optionRequest(seller, product, CatalogSupport.optionBody("Size", "a", "b"))));
```

## Prevention / lessons
Pass `raceAll` a lambda that builds the request, never a prebuilt builder.

## Verification
`./mvnw spotless:apply` and `./mvnw verify` (see the commit).
