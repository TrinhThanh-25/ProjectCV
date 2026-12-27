# A losing Confirm overwrites the published sizes of a confirmed Image

- **Date/time found:** 2026-12-19 17:41 (+07:00)
- **Status:** open
- **Severity:** medium
- **Module / feature:** media / Confirm
- **Found by:** transaction-locking review on `docs/idempotency-rules` (`.scratch/transaction-locking-review/report.md`, row 14); failing test `MediaConfirmConsistencyIT.laterConfirmCannotReplaceConfirmedContent` (G16)
- **Fixed by:** none yet

## What
`ConfirmImageService.confirm` writes the processed sizes to deterministic S3 keys (`src/main/java/com/trinhthanh/marketplace/media/internal/service/ConfirmImageService.java:110-112`) **before** the guarded `markConfirmed` (`:113`). A second Confirm that read different raw content overwrites the winner's public files, loses the guard, and still answers 200. The row keeps the winner's width and height, so the row and the files disagree. The audit report's suggested fix ("make the confirm update conditional") is already in place (`ImageRepository.java:29-42`) and does not help.

## Root cause
The guard protects the row but not the external write that comes before it.

## Fix
Not done. Claim before publishing: a guarded `PENDING → PROCESSING` (or a processing token) before writing the final keys, or write under a per-attempt prefix and copy only after winning.

## Lesson
When a guarded database write follows an external write, the guard has to come first, or the external write has to go where a loser cannot overwrite the winner.
