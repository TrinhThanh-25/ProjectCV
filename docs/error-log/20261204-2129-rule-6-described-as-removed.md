# architecture.md described rule 6 as removed while its check still runs

- **Date/time found:** 2026-12-04 21:29 (+07:00)
- **Status:** resolved
- **Severity:** medium
- **Module / feature:** docs / engineering-foundation Phase 3
- **Found by:** code-review Standards axis on `docs/engineering-foundation` since `feat/accounts-and-auth`
- **Fixed by:** `73b31cb` docs: fix the defects the standards review found

## What
architecture.md rule 6 read "Removed: there is no mapper layer", but `ArchitectureRulesTest.rule06_…`, the mapper naming rules and the `Mapper` layer still run until Phase 4. This broke decision 1, that tags state what is true today.

## Root cause
The approved removal (ADR-0039) was written as if the Phase 4 code change had already happened.

## Fix
Rule 6 is restored and marked legacy until Phase 4, with a pointer to `## Planned`. The layering intro says the test still checks the legacy `mapper` package.

## Lesson
A decision that needs code to take effect changes the rule text only in the commit that changes the code. Until then the doc says legacy and points to Planned.
