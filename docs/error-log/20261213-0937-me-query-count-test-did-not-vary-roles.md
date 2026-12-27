# `MeIT.queryCountIsConstant` compared two Users with identical Roles

- **Date/time found:** 2026-12-13 09:37 (+07:00)
- **Status:** resolved
- **Severity:** low
- **Module / feature:** identity / profile-and-avatar ticket 01
- **Found by:** code-review Spec axis on `feat/profile-and-avatar` (uncommitted change)
- **Fixed by:** uncommitted

## What
testing.md requires an N+1 guard that varies the collection it guards. Ticket 01 says the User view reads `user_roles`, but both Users in the test had one Role (`BUYER`), so the test could not fail on an N+1 over Roles.

## Root cause
The test registered two Users the same way, and its display name ("one Role vs two") described an intent the setup did not carry out.

## Fix
The second User is given `SELLER` through `IdentityDb.grantRole` and signs in again. The test asserts the two Role counts (1 and 2) as well as the equal statement counts.

## Lesson
An N+1 guard asserts the size of the collection it varies, not only the query count.
