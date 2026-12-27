# The identity-module plan had a move-only commit that cannot pass verify

- **Date/time found:** 2026-12-07 14:55 (+07:00)
- **Status:** resolved
- **Severity:** high
- **Module / feature:** user / identity-module spec, ticket 02
- **Found by:** ticket-review of `.scratch/identity-module` on `refactor/identity-module`
- **Fixed by:** `uncommitted` (spec and ticket edits made after the review)

## What
Ticket 02 asked for a commit that only moves the `user` packages to `identity`, with the code rename in a later commit. `ErrorCodeConventionTest` (`violationsOf`, lines 80–90) takes the required prefix from the enum's package, so the 25 `USER_*` codes in module `identity` fail it. That commit would be red, against the spec's rule that every commit passes `./mvnw verify`.

## Root cause
The plan treated "pure rename" as a git-history goal and did not check which tests derive rules from package names.

## Fix
Ticket 02 and the spec's Commits section now put the package move and the code rename in one commit. Git still detects the moved files as renames by similarity. `ErrorCodeConventionTest` guards it.

## Lesson
Before planning a move-only commit, check the tests that compute rules from package or module names (`ErrorCodeConventionTest`, `ModularityTest`, ArchUnit rules).
