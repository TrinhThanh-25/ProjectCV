# Accepted ADRs 0019, 0020 and 0022 were edited inline

- **Date/time found:** 2026-12-04 21:29 (+07:00)
- **Status:** resolved
- **Severity:** low
- **Module / feature:** docs / engineering-foundation Phase 3
- **Found by:** code-review Standards axis on `docs/engineering-foundation` since `feat/accounts-and-auth`
- **Fixed by:** `73b31cb` docs: fix the defects the standards review found

## What
The dangling open-decision references in ADR-0019:7, ADR-0020:7 and ADR-0022:21 were fixed by rewriting the sentences. The new standards README says an accepted ADR's text is not rewritten, and that a correction is a dated `## Note`.

## Root cause
The README rule was written after the inline edits and was not applied back to them.

## Fix
The inline edits are reverted. Each ADR gets an `Amended: 2026-12-04` line and a `## Note` mapping the old number to its `OD-NN` ID.

## Lesson
After writing a process rule, re-check the same branch's earlier commits against it.
