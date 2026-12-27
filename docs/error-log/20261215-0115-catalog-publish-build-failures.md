# 20261215-0115 — The first build of Publish Products failed two gates

- **Date/time found:** 2026-12-15 01:05 (+07:00)
- **Date/time resolved:** 2026-12-15 01:20 (+07:00)
- **Status:** resolved
- **Severity:** low
- **Module / feature:** catalog / publish products
- **Related issue / spec:** `.scratch/catalog-and-stock/issues/04-publish-products.md`
- **Related commits:**
  - Introduced by: uncommitted
  - Fixed by: uncommitted (same commit as the feature)
- **Related branch / PR:** feat/catalog-and-stock

## What occurred
1. `-Werror`: the new `ProductPublishIT` used the deprecated `isUnprocessableEntity()`.
2. `ProductPublishIT.republishKeepsFirstPublication` got 401: advancing the test `Clock` by one hour expired the access token.
3. SpotBugs `CRLF_INJECTION_LOGS` on the new `publish` log line (Product ID and Shop ID, both UUIDs).

## Evidence
- **Failing commands:** `./mvnw verify`: `warnings found and -Werror specified`; `Status expected:<200> but was:<401>`; `CRLF_INJECTION_LOGS ... ProductService.java`.

## Root cause
The standards' gates were not applied while writing: the existing `isUnprocessableContent()`, the token lifetime against a moved `Clock`, and the per-method SpotBugs exclusion for UUID-only log lines.

## Risks it brings
None at runtime: the build caught all three before commit.

## How we solved it
`isUnprocessableContent()`; the test moves the `Clock` by one minute; `publish` added to the `ProductService` exclusion in `spotbugs-exclude.xml` (UUIDs only), with the Shop ID read into a local `UUID` first.

## Code before
```java
.andExpect(status().isUnprocessableEntity())
```

## Code after
```java
.andExpect(status().isUnprocessableContent())
```

## Prevention / lessons
Copy the assertions and log-line exclusions of the sibling tickets; keep `Clock` moves inside the access token's lifetime.

## Verification
`./mvnw verify` green (see the commit).
