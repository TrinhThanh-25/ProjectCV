# 20261215-0000 — The first build of Options, Variants and Stock failed four gates in a row

- **Date/time found:** 2026-12-14 23:54 (+07:00)
- **Date/time resolved:** 2026-12-15 00:03 (+07:00)
- **Status:** resolved
- **Severity:** low
- **Module / feature:** catalog, inventory / options, variants and stock
- **Related issue / spec:** `.scratch/catalog-and-stock/issues/03-options-variants-and-stock.md`
- **Related commits:**
  - Introduced by: uncommitted
  - Fixed by: uncommitted (same commit as the feature)
- **Related branch / PR:** feat/catalog-and-stock

## What occurred
New code and tests failed, one gate after another, before `./mvnw verify` went green:
1. `-Werror`: `OperatorPrecedence` in `VariantRequest`, and the deprecated `isUnprocessableEntity()` in new tests.
2. NullAway: `JdbcTemplate.queryForMap` (`Map<String, @Nullable Object>`) and unboxing a nullable `queryForObject` in new tests.
3. Hibernate schema validation: `found [bpchar (Types#CHAR)], but expecting [char(3) (Types#VARCHAR)]` for `variants.price_currency`, so the whole application context failed to start.
4. SpotBugs: `CRLF_INJECTION_LOGS`, `EI_EXPOSE_REP`/`EI_EXPOSE_REP2` on the new request records, `THROWS_METHOD_THROWS_RUNTIMEEXCEPTION` on a helper returning `RuntimeException`.
5. `OpenApiDriftIT`: the committed spec lacked the new endpoints and error codes.

## Evidence
- **Failing commands:** `./mvnw -o test-compile`, then `./mvnw verify` (context start-up error, SpotBugs list, drift test).

## Root cause
Gate rules this repository enforces were not applied while writing: `char(3)` needs `@JdbcTypeCode(SqlTypes.CHAR)` for Hibernate's validator; records holding a `List` must copy it; a service maps a unique violation to `Optional<DomainException>` and rethrows the original, as `ShopService` does; an API change needs the regenerated spec.

## Risks it brings
None at runtime: every failure was caught by the build before commit.

## How we solved it
`MoneyColumns.currency` carries `@JdbcTypeCode(SqlTypes.CHAR)`. `List.copyOf` in the compact constructors of `OptionRequest` and `VariantRequest`. `VariantService.answer` returns `Optional<DomainException>`. A UUID-only `CRLF_INJECTION_LOGS` exclusion for the two create log lines. Parenthesised the price check, used `isUnprocessableContent()`, typed the test maps with `@Nullable`, regenerated `docs/api/openapi.yaml`.

## Code before
```java
@Column(name = "currency", nullable = false, length = 3, columnDefinition = "char(3)")
private String currency;
```

## Code after
```java
@JdbcTypeCode(SqlTypes.CHAR)
@Column(name = "currency", nullable = false, length = 3)
private String currency;
```

## Prevention / lessons
Copy records' lists, map char(n) columns with `SqlTypes.CHAR`, and regenerate the spec after any API change, before the first `verify`.

## Verification
`./mvnw verify` green: 515 tests, SpotBugs clean, OpenAPI drift green.
