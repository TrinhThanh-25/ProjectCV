# `CurrentUserApi.id()`, `roles()` and `hasRole()` have no Javadoc

- **Date/time found:** 2026-12-07 16:14 (+07:00)
- **Status:** resolved
- **Severity:** low
- **Module / feature:** identity / identity-module ticket 03
- **Found by:** code-review Standards axis of `4f7f2f9...HEAD` on `refactor/identity-module`
- **Fixed by:** `2686c04` docs(identity): fix the errors the review found

## What
code-quality.md#javadoc says: "Every public `*Api` type and method has Javadoc. *(review)*". `CurrentUser` was renamed to the public `identity.CurrentUserApi`, which puts it under that rule. `sessionId()` has Javadoc, but `id()`, `roles()` and the default `hasRole(Role)` have none.

## Root cause
The rename gave the type the `*Api` suffix, but nobody re-checked the review-only Javadoc rule that the suffix triggers.

## Fix
None yet. Fix: add a summary sentence to each of the three methods.

## Lesson
A rename to `*Api` re-checks the `*Api` Javadoc rule.
