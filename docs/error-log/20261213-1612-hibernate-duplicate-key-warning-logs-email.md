# Hibernate's duplicate-key warning writes a full email address to the log

- **Date/time found:** 2026-12-13 16:12 (+07:00)
- **Status:** open
- **Severity:** medium
- **Module / feature:** identity, platform / profile-and-avatar
- **Found by:** failing assertion while adding `EmailChangeLoggingIT.failedProofsLogTheirOutcome` on `feat/profile-and-avatar`
- **Fixed by:** none yet

## What
security.md says: "Logs identify a User by ID, never by email... A value that really must appear is masked" *(review)*. When a unique key fails, Hibernate logs `ERROR: duplicate key value violates unique constraint "uk_users_email"  Detail: Key (email)=(<full address>) already exists.` (logger `org.hibernate.orm.jdbc.error`, HHH000247, level WARN). The Email change proof hits it when the Pending email was taken in the meantime (`IDENTITY_EMAIL_TAKEN`). Registration races and any other duplicate email insert almost certainly hit the same warning.

## Root cause
Nothing sets a level for `org.hibernate.orm.jdbc.error`, so the default prints the PostgreSQL detail line. The existing `EmailChangeLoggingIT.noSecretsInLogs` never exercises a unique-key failure.

## Fix
None yet. Options: set `logging.level.org.hibernate.orm.jdbc.error` to `ERROR` or `OFF` in `application.yml`, or add a log filter that masks `Key (email)=(...)`. Then assert on the address in `failedProofsLogTheirOutcome`.

## Lesson
A log-capture test must include the failure paths the database itself reports on, not only the application's own log lines.
