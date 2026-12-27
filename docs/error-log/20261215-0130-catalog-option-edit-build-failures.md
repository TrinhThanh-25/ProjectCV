# 20261215-0130 — The first build of Option edits and Variant delete failed three gates

- **Date/time found:** 2026-12-15 01:30 (+07:00)
- **Date/time resolved:** 2026-12-15 01:45 (+07:00)
- **Status:** resolved
- **Severity:** low
- **Module / feature:** catalog / edit options and delete variants
- **Related issue / spec:** `.scratch/catalog-and-stock/issues/05-edit-options-and-delete-variants.md`
- **Related commits:**
  - Introduced by: uncommitted
  - Fixed by: uncommitted (same commit as the feature)
- **Related branch / PR:** feat/catalog-and-stock

## What occurred
1. NullAway: `List<UUID>` passed where `List<@Nullable UUID>` was expected, and an unboxed `jdbc.queryForObject` result in two tests.
2. SpotBugs `CRLF_INJECTION_LOGS` on the new `replace` and `delete` log lines (Product, Option and Variant IDs, all UUIDs).
3. The 400 for a value ID that is not the Option's needs `PlatformErrorCode.VALIDATION_FAILED`, and `catalog` did not declare `platform::exception`.

## Evidence
- **Failing commands:** `./mvnw verify`: `[NullAway] incompatible types`, `unboxing of a @Nullable expression`, `CRLF_INJECTION_LOGS ... ProductOptionService.java`.

## Root cause
The per-method SpotBugs exclusion and the nullness rules of the sibling tickets were not applied while writing. The module edge was a spec gap: the spec lists the 400 but not the dependency it needs.

## Risks it brings
None at runtime: the build caught all of them before commit. The new edge `catalog` to `platform::exception` is recorded in `package-info`, architecture.md and the spec.

## How we solved it
Typed the list with `Collectors.<@Nullable UUID>toList()`, null-checked the counts, extended the exclusion to `~create|replace|delete`, and declared the edge.

## Prevention / lessons
Extend the catalog's SpotBugs exclusion in the same edit that adds a log line.

## Verification
`./mvnw verify` green (see the commit).
