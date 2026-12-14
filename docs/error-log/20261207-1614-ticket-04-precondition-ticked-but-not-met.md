# Ticket 04 ticks "addresses ticket 01 is merged" but that commit is not on the branch

- **Date/time found:** 2026-12-07 16:14 (+07:00)
- **Status:** resolved
- **Severity:** low
- **Module / feature:** user / identity-module ticket 04, addresses ticket 01
- **Found by:** code-review Spec axis of `4f7f2f9...HEAD` on `refactor/identity-module`
- **Fixed by:** `2686c04` docs(identity): fix the errors the review found

## What
`.scratch/identity-module/issues/04-extract-user-module-and-lock-api.md:16` is ticked: "The open `addresses` ticket 01 (the `Location` header removal) is merged before this ticket starts, or the conflict … is resolved in favour of that fix." `git merge-base --is-ancestor 7f8fb33 HEAD` says the fix is not an ancestor, and `.scratch/addresses/spec.md:3` still says ticket 01 stays open until 7f8fb33 is merged. The address controller has no `Location` header, so the code meets the fix's intent. But the checkbox does not say which of its two branches was taken, and the addresses spec status is now out of date.

## Root cause
The ticket's either-or precondition was ticked without recording which option was used.

## Fix
None yet. Fix: record in ticket 04 that the controller matches the fix without the merge, and update the addresses spec status (close ticket 01, or keep it open until 7f8fb33 merges).

## Lesson
When an either-or checkbox is ticked, write down which option was taken.

## Update 2026-12-07
The box in ticket 04 is unticked and the ticket's Comments say commit `7f8fb33` still has to be merged. The moved controller already returns no `Location` header.
