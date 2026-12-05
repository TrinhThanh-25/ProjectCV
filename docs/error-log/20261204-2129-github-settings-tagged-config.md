# GitHub-only settings were tagged `(config)`

- **Date/time found:** 2026-12-04 21:29 (+07:00)
- **Status:** resolved
- **Severity:** low
- **Module / feature:** docs / engineering-foundation Phase 3
- **Found by:** code-review Standards axis on `docs/engineering-foundation` since `feat/accounts-and-auth`
- **Fixed by:** `73b31cb` docs: fix the defects the standards review found

## What
git.md (branch protection, squash merge) and delivery.md (public repository) used `(config: GitHub settings, not visible in the repository)`. ADR-0036 decision 1 says `(config)` names a setting that exists in the repository.

## Root cause
Recording the settings as text (fix 15 #8) was mixed up with tagging them.

## Fix
The settings are recorded as plain text and tagged `(review)`. delivery.md says branch protection should require all eight checks, and git.md links there.

## Lesson
A setting outside the repository is never `(config)`. Only a file in the repository makes it `(config)`.
