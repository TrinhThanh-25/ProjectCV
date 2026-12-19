# The cleanup of a failed Email change proof deletes a newer issuance

- **Date/time found:** 2026-12-19 17:41 (+07:00)
- **Status:** resolved
- **Severity:** medium
- **Module / feature:** identity / email change
- **Found by:** transaction-locking review on `docs/idempotency-rules`; confirmed by the failing race test, then by the passing re-run after the fix (`EmailChangeIssuanceRaceIT.failedProofCleanupKeepsANewerIssuance`)
- **Fixed by:** `uncommitted`

## What
After a proof hit the email unique key, `EmailChangeService.prove` called `discard(userId)`, which deleted the User's row. A newer start that committed meanwhile lost its Pending email. Deleting by row id is not enough either: a new start upserts in place and keeps the id.

## Root cause
The cleanup named the User, not the row and code it had read.

## Fix
`EmailChangeWriter.check` throws `PendingEmailTakenException(rowId, codeHash)`; `prove` calls `discard(Target.ofIssued(rowId, codeHash))`, which runs `delete ... where id = :id and code_hash = :codeHash`.

## Lesson
Cleanup after a failed write deletes what it read, with the value it read.
