# The boundary rule for `user → identity` forbids only `identity.internal..`, not every non-root package

- **Date/time found:** 2026-12-07 16:14 (+07:00)
- **Status:** resolved
- **Severity:** low
- **Module / feature:** identity / identity-module ticket 05
- **Found by:** code-review Spec axis of `4f7f2f9...HEAD` on `refactor/identity-module`
- **Fixed by:** `2686c04` docs(identity): fix the errors the review found

## What
Ticket 05 requires `IdentityBoundariesTest` to fail on "`user..` using `identity..` outside its root package". `IdentityBoundariesTest.usesOnlyTheRootOf` (line 62) forbids only `resideInAPackage(module + ".internal..")`. A class in any other sub-package, such as `identity.foo`, would pass the rule. Nothing in that shape exists today, so no current code breaks it, but the test is weaker than the requirement.

## Root cause
The rule was written against today's package layout (root plus `internal`) instead of the requirement's wording.

## Fix
None yet. Fix: assert that `user..` depends on `identity..` only through classes whose package is exactly the `identity` root (for example `resideInAPackage(identity..).and(not(resideInAPackage(identity)))`). Keep `ruleCatchesViolations` proving that the rule fails.

## Lesson
An ArchUnit rule encodes the requirement's wording ("outside its root"), not the current layout.

## Update 2026-12-07
`usesOnlyTheRootOf` now forbids every sub-package of the target module, not only `internal`. `rootPackageRuleBitesOutsideInternal` shows it failing on a non-internal sub-package (`platform` against `shared`).
