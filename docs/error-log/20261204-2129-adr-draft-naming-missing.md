# ADR draft naming left out of git.md and ADR-0036

- **Date/time found:** 2026-12-04 21:29 (+07:00)
- **Status:** resolved
- **Severity:** low
- **Module / feature:** docs / engineering-foundation Phase 3
- **Found by:** code-review Standards axis on `docs/engineering-foundation` since `feat/accounts-and-auth`
- **Fixed by:** `73b31cb` docs: fix the defects the standards review found

## What
git.md said a branch may use the next free ADR number and the merge renumbers it. ADR-0036 decision 6 left out the `draft-<slug>.md` naming that decision 10 approved.

## Root cause
The draft step was dropped while condensing the decision, influenced by this branch numbering its own ADRs 0036–0039 at the user's request.

## Fix
git.md and ADR-0036 now say a new ADR is drafted as `draft-<slug>.md` and takes its number at merge. ADR-0036 records 0036–0039 as a one-off.

## Lesson
Check each rule written from a decision against the decision's Answer text, not against what the current branch does.
