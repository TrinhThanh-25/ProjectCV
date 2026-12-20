# StaleEmailSuppressionIT is switched off with @Disabled

- **Date/time found:** 2026-12-19 21:31 (+07:00)
- **Date/time resolved:** 2026-12-20
- **Status:** resolved
- **Severity:** low
- **Module / feature:** notification / transactional emails
- **Found by:** architecture survey on `docs/idempotency-rules` (`.scratch/architecture-review/2026-12-19-survey.md`, candidate 5), confirmed by reading the code on 2026-12-20
- **Fixed by:** the class was deleted with the 2026-12-19 decision recorded in `.scratch/email-verification-and-reset/spec.md` (architecture-review ticket 01)

## What
`src/test/java/com/trinhthanh/marketplace/notification/internal/service/StaleEmailSuppressionIT.java:52` disables the whole class with `@Disabled("Decided 2026-12-19: a late, replaced or used event still sends its email, so NTF-24..32 are not required")`. testing.md (test integrity) bans `@Disabled`. The decision it cites is recorded nowhere else.

## Root cause
The behaviour was dropped by a decision, but the test was switched off instead of deleted, and the decision was not written into the notification spec.

## Fix
Decided 2026-12-20: record the decision in the notification spec under `.scratch/`, then delete the class with that reason in the commit message. Code fix: ticket in `.scratch/architecture-review/`.

## Lesson
A test for behaviour that was dropped on purpose is deleted with the decision cited, never left disabled.
