# Email change checks the password with BCrypt inside the idempotency filter's transaction

- **Date/time found:** 2026-12-19 21:30 (+07:00)
- **Status:** resolved
- **Severity:** medium
- **Module / feature:** identity / email change
- **Found by:** architecture survey on `docs/idempotency-rules` (`.scratch/architecture-review/2026-12-19-survey.md`, candidate 2), confirmed by reading the code on 2026-12-20
- **Fixed by:** ticket 03 of the architecture review

## What
`POST /api/v1/me/email-change` is `@Idempotent`. `IdempotentExecutionFilter` runs the whole request in one `TransactionTemplate`, so with a key, `EmailChangeService.start` runs `passwordEncoder.matches` (BCrypt) inside that transaction, and the User-row lock the writer takes is held until the filter commits. This breaks transactions.md: no slow CPU work inside a transaction.

## Root cause
concurrency.md described only the service-level path (`IdempotencyApi.execute` inside the service's own transaction). The filter path and its whole-request transaction were never written down, so nothing stopped an endpoint with an orchestrator doing slow work from using it.

## Fix
Decided 2026-12-20: Email change moves to `IdempotencyApi.execute` from its writer, and concurrency.md now says `@Idempotent` is only for an endpoint whose whole request is short database work ([the two-paths ADR](../adr/draft-two-idempotency-paths-split-by-slow-work.md)). Code fix: ticket in `.scratch/architecture-review/`.

## Lesson
A mechanism that opens a transaction for someone else must state what may run inside it.

## Update 2026-12-20

`EmailChangeController.start` no longer uses `@Idempotent`; `EmailChangeWriter.issue` claims the key in its own transaction, after the BCrypt check (`EmailChangeIdempotencyIT`). A wrong password is no longer stored, so a retry with the same key counts its own failure.
