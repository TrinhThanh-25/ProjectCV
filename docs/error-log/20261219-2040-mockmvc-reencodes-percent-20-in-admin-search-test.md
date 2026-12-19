# `IdentityRulesIT.searchTermTrimmed` sent a doubly encoded search term

- **Date/time found:** 2026-12-19 20:40 (+07:00)
- **Status:** resolved
- **Severity:** low
- **Module / feature:** identity (tests) / Admin user list
- **Found by:** failing tests in `.scratch/auth-concurrency-audit/verification-reset-report.md`: `IdentityRulesIT.searchTermTrimmed` (G15, ADM-27)
- **Fixed by:** uncommitted

## What
The test called `get("/api/v1/admin/users?q=%20%20x%20%20")`. MockMvc encodes a URL template again, so `q` reached the controller as the text `%20%20x%20%20` and matched nothing. Production already strips `q` in `AdminUserListParams`.

## Root cause
The test was wrong, not the code.

## Fix
The test sends the padded term with `.param("q", "  " + marker + "  ")`. No production change.

## Lesson
Send query values with `.param(...)`, not a pre-encoded URL.
