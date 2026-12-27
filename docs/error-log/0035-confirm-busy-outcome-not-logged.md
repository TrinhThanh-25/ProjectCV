# 0035 — A Confirm turned away as busy logged no outcome

- **Date/time found:** 2026-12-01 18:10 (+07:00)
- **Date/time resolved:** 2026-12-01 18:15 (+07:00)
- **Status:** resolved
- **Severity:** low
- **Module / feature:** media / repeat and concurrent Confirm
- **Related issue / spec:** `.scratch/media-upload/issues/06-repeat-and-concurrent-confirm.md`
- **Related commits:**
  - Introduced by: uncommitted ticket 06 work (never committed in this state)
  - Fixed by: the ticket 06 commit
- **Related branch / PR:** feat/accounts-and-auth

## What occurred
The spec (Observability) requires Confirm to log the Image ID, the outcome including busy, and the processing time. `MEDIA_PROCESSING_BUSY` was thrown by `ProcessingPermits` with no log line.

```text
Found by the Standards and Spec reviews of ticket 06.
```

## Evidence
- **Logs:** n/a
- **Failing test or command:** none; found by reading the diff
- **Stack trace:** n/a
- **Database state:** n/a
- **Request / response:** n/a
- **Screenshots / files:** n/a

## Root cause
The spec (Observability) requires Confirm to log the Image ID, the outcome including busy, and the processing time. `MEDIA_PROCESSING_BUSY` was thrown by `ProcessingPermits` with no log line.

## Risks it brings
Low: a misleading comment or a missing log line. No data or security impact.

## How we solved it
`ConfirmImageService` now catches the busy failure, logs `outcome=busy` with the Image ID and time, and rethrows.

## Code before
See the review description above.

## Code after
See `ImageRecords.java` and `ConfirmImageService.java` in the ticket 06 commit.

## Prevention / lessons
Re-read inserted code against the doc comments around it before running review.

## Verification
`./mvnw verify` green after the fix.
