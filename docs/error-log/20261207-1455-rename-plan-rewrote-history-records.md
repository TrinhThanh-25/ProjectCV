# The identity-module tickets would have rewritten error-log entries and frozen specs

- **Date/time found:** 2026-12-07 14:55 (+07:00)
- **Status:** resolved
- **Severity:** medium
- **Module / feature:** user / identity-module spec, tickets 02 and 05
- **Found by:** ticket-review of `.scratch/identity-module` on `refactor/identity-module`
- **Fixed by:** `uncommitted` (spec and ticket edits made after the review)

## What
Ticket 02 asked that "every spec, ticket, test and doc that names an account code" use the new `IDENTITY_*` name, and ticket 05 asked to update the tests tables of the frozen `email-verification-and-reset`, `google-sign-in` and `admin-user-management` specs. About ten error-log entries name `USER_*` codes. The error-log README says old entries are not rewritten, and specs.md#lifecycle freezes a finished spec as a record.

## Root cause
A blanket "update every mention" item did not separate living documents from history records.

## Fix
Tickets 02 and 05 now limit the update to the standards, `CONTEXT.md`, living specs and tests. History records keep the old names, and the identity-module ADR states the mapping. Checked at review.

## Lesson
A rename ticket lists which documents are living and which are records before it says "update every mention".
