# The error-log template choice was stated twice and disagreed

- **Date/time found:** 2026-12-04 21:29 (+07:00)
- **Status:** resolved
- **Severity:** medium
- **Module / feature:** docs / engineering-foundation Phase 3
- **Found by:** code-review Standards axis on `docs/engineering-foundation` since `feat/accounts-and-auth`
- **Fixed by:** `73b31cb` docs: fix the defects the standards review found

## What
CLAUDE.md sent every review finding to the short template. The error-log README sent a review finding that "reached a merged branch" to the full template. Fix 15 #10 requires one owner per rule.

## Root cause
When the error-log rule was split between CLAUDE.md (when to log) and the README (how), the template choice was left in both.

## Fix
Only the README chooses the template. CLAUDE.md keeps the triggers and links to the README. The README also says a fix updates the Status line plus an `## Update` section.

## Lesson
When splitting a rule between an always-loaded file and its detail doc, grep the always-loaded file for every noun of the detail doc.
