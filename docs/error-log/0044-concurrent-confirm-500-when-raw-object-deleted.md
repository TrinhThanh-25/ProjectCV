# 0044 — A Confirm returns 500 when the raw upload is deleted between its size check and its read

- **Date/time found:** 2026-12-01 19:10 (+07:00)
- **Date/time resolved:** —
- **Status:** open
- **Severity:** medium
- **Module / feature:** media / repeat and concurrent Confirm
- **Related issue / spec:** `.scratch/media-upload/issues/06-repeat-and-concurrent-confirm.md (spec story 9)`
- **Related commits:**
  - Introduced by: `2f9a2b3` feat(media): confirm an Image and serve its public URLs (window widened by `079bb09`, which added the up-to-10 s permit wait)
  - Fixed by: —
- **Related branch / PR:** feat/accounts-and-auth

## What occurred
The Spec review found that story 9 ("Confirming twice, or from two tabs at once, to simply succeed") can fail. Confirm B passes `storage.sizeOf(rawKey)` and then waits for a processing permit. Meanwhile Confirm A finishes and calls `deleteRawUpload`. B then calls `storage.read(rawKey)`, `S3ImageStorage.read` throws `NoSuchKeyException`, nothing catches it, and B returns 500. The same thing happens when the cleanup job deletes the raw object in that window, where the answer should be 404.

Found by the `code-review` skill (media-upload, `d6ae9e1...HEAD`).

```text
ConfirmImageService.java:70  OptionalLong stored = storage.sizeOf(rawKey);
ConfirmImageService.java:82  permits.acquire();            // may wait up to 10 s
ConfirmImageService.java:93  byte[] raw = storage.read(rawKey);   // NoSuchKeyException -> 500
S3ImageStorage.java:55-57  read() does not translate NoSuchKeyException (sizeOf() at :49 does)
```

## Evidence
- **Logs:** n/a (found in review)
- **Failing test or command:** n/a (found in review)
- **Stack trace:** n/a
- **Database state:** n/a
- **Request / response:** n/a
- **Screenshots / files:** n/a

Found by code reading during review; not reproduced. `RepeatConfirmIT` passes only because, with the default cap of 2, both Confirms read before either deletes.

## Root cause
The missing-object case is handled only at `sizeOf` (time of check), not at `read` (time of use). The permit wait added in 079bb09 makes the gap between them long.

## Risks it brings
Medium. A user double-clicking Confirm under load gets a 500, against an explicit P2 story. The error also pollutes error-rate alerting.

## How we solved it
Not fixed. Proposed fix: make `ImageStorage.read` return `Optional<byte[]>` (or throw a typed not-found), and on a missing object reuse the `isConfirmed` fallback at :73 (200 if confirmed, otherwise 404/not-uploaded). Write the failing test first: a cap of 1, Confirm A holds the permit via a latch, B waits, A completes, then assert B is 200 with an equal body.

## Code before
```java
byte[] raw = storage.read(rawKey);
```

## Code after
```java
// proposed
Optional<byte[]> raw = storage.read(rawKey);
if (raw.isEmpty()) return alreadyConfirmedOrNotUploaded(imageId, started);
```

## Prevention / lessons
Treat every S3 read after a check as able to miss. Concurrency tests should force the losing interleaving with latches, not rely on timing.

## Verification
Not yet verified: open.
