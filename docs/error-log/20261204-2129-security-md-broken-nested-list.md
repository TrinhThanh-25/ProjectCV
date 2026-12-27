# A tag rewrite left a broken nested list in security.md

- **Date/time found:** 2026-12-04 21:29 (+07:00)
- **Status:** resolved
- **Severity:** low
- **Module / feature:** docs / engineering-foundation Phase 3
- **Found by:** code-review Standards axis on `docs/engineering-foundation` since `feat/accounts-and-auth`
- **Fixed by:** `73b31cb` docs: fix the defects the standards review found

## What
security.md "Browser clients" ended with `  -   - *(auto: …)*`, an empty list item holding a nested one.

## Root cause
A scripted tag replacement matched the line's prefix as well as the tag, and the replacement value repeated the prefix.

## Fix
The line is now `  - *(auto: `RegisterAndLoginIT`, `RefreshIT`)*`.

## Lesson
After a scripted rewrite, diff-read the changed lines, not only the grep counts.
