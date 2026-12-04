# ADR-0006 got a note without the `Amended` line

- **Date/time found:** 2026-12-04 21:29 (+07:00)
- **Status:** resolved
- **Severity:** low
- **Module / feature:** docs / engineering-foundation Phase 3
- **Found by:** code-review Standards axis on `docs/engineering-foundation` since `feat/accounts-and-auth`
- **Fixed by:** `73b31cb` docs: fix the defects the standards review found

## What
ADR-0006 gained a `## Note` (token family → Session) but no `Amended: <date>` line, which the standards README requires.

## Root cause
The amendment format was settled after the note was written.

## Fix
Added `- Amended: 2026-12-04, see the note below`.

## Lesson
Same lesson as the inline ADR edits: re-apply a new format to the earlier commits.
