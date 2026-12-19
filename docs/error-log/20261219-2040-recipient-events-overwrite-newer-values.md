# A late older event overwrote the newer Recipient email or name

- **Date/time found:** 2026-12-19 20:40 (+07:00)
- **Status:** resolved
- **Severity:** medium
- **Module / feature:** notification / Recipient directory
- **Found by:** failing tests in `.scratch/auth-concurrency-audit/verification-reset-report.md`: `RecipientEventOrderingIT` (3 tests, G17)
- **Fixed by:** uncommitted

## What
`RecipientDirectoryService` set a field from every change event whatever its time. Events are delivered at least once and unordered, so an older email-change event delivered late replaced the newer address, and mail then went to an old address.

## Root cause
The table kept no time per field, so an older event could not be told from a newer one; the code comment accepted this for the name and the tests required it fixed.

## Fix
Migration `V2026_12_19_1800__recipients_field_change_times.sql` adds `email_changed_at` and `display_name_changed_at`; the update statements apply only if the event is newer. Guarded by the three tests.

## Lesson
A projection fed by unordered events keeps the time of each field it sets.
