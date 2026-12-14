# architecture.md plans an `identity → media` avatar edge that the identity spec forbids

- **Date/time found:** 2026-12-07 16:14 (+07:00)
- **Status:** resolved
- **Severity:** low
- **Module / feature:** identity / identity-module ticket 05
- **Found by:** code-review Standards axis of `4f7f2f9...HEAD` on `refactor/identity-module`
- **Fixed by:** `2686c04` docs(identity): fix the errors the review found

## What
`docs/standards/architecture.md:21` (the `identity` row) still says "Planned: `media`, for the avatar". The spec's Out of Scope says the avatar and profile feature "belongs in the new `user` module later (`user → media → identity`), never in `identity`, or `media` and `identity` would form a cycle". `media` already depends on `identity::events`, so the planned edge would create a cycle. The `user` row (line 22) already says "Profile and avatar later". The two rows now disagree about where the avatar goes.

## Root cause
The `identity` row was renamed from the old `user` row, and its Planned clause was carried over unchanged.

## Fix
None yet. Fix: remove the planned `media` edge from the `identity` row, and state the planned `user → media` edge (ADR-0022) on the `user` row.

## Lesson
When a module row is split, check every Planned clause against the new dependency direction.
