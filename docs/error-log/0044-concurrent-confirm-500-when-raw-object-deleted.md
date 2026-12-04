# 0044 — A Confirm returns 500 when the raw upload is deleted between its size check and its read

- **Date/time found:** 2026-12-01 19:10 (+07:00)
- **Date/time resolved:** 2026-12-04 15:35 (+07:00)
- **Status:** resolved
- **Severity:** medium
- **Module / feature:** media / repeat and concurrent Confirm
- **Related issue / spec:** `.scratch/media-upload/issues/06-repeat-and-concurrent-confirm.md (spec story 9)`
- **Related commits:**
  - Introduced by: `2f9a2b3` feat(media): confirm an Image and serve its public URLs (window widened by `079bb09`, which added the up-to-10 s permit wait)
  - Fixed by: `fix(media): a Confirm whose raw upload vanished while it waited answers 200 or 404` (this commit)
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
- **Logs:** the parked Confirm logged `NoSuchKeyException` from `S3ImageStorage.read`
- **Failing test or command:** `./mvnw -Dit.test=ConfirmRaceIT verify` (new test, written before the fix): both tests failed
- **Stack trace:** see below
- **Database state:** n/a
- **Request / response:** `POST /api/v1/me/images/{id}/confirm` → 500 (expected 200, and 404 when the cleanup job won)
- **Screenshots / files:** n/a

It was found by code reading during the review, then reproduced deterministically. `RepeatConfirmIT` passed only because, with the default cap of 2, both Confirms read before either deleted. `ConfirmRaceIT` sets the cap to 1 and holds the only permit, so the Confirm under test is parked in `ProcessingPermits.acquire` (detected from its thread's stack), after its size check and before its read. While it is parked, the test either plays the other Confirm's effects (flip the row, delete the raw upload) or runs the real cleanup job with the clock moved 25 h on.

```text
software.amazon.awssdk.services.s3.model.NoSuchKeyException: The specified key does not exist. (Service: S3, Status Code: 404, ...)
[ERROR] ConfirmRaceIT.anotherConfirmFinishedFirst:110  expected: 200  but was: 500
[ERROR] ConfirmRaceIT.cleanupJobWonWhileWaiting:134    expected: 404  but was: 500
[ERROR] Tests run: 2, Failures: 2, Errors: 0, Skipped: 0
```

## Root cause
The missing-object case is handled only at `sizeOf` (time of check), not at `read` (time of use). The permit wait added in 079bb09 makes the gap between them long.

## Risks it brings
Medium. A user double-clicking Confirm under load gets a 500, against an explicit P2 story. The error also pollutes error-rate alerting.

## How we solved it
1. Wrote `ConfirmRaceIT` first and watched both cases fail with 500.
2. `ImageStorage.read` now returns `Optional<byte[]>`. `S3ImageStorage.read` maps `NoSuchKeyException` to empty, as `sizeOf` already did.
3. `ConfirmImageService` answers a missing raw upload, whether seen at the size check or at the read, with one helper, `rawUploadMissing`. It re-reads the caller's row:
   - gone → 404 `MEDIA_IMAGE_NOT_FOUND` (`outcome=gone`)
   - CONFIRMED → 200 with the same body (`outcome=already-confirmed`)
   - still PENDING → `MEDIA_IMAGE_NOT_UPLOADED`

   The size-check site used to answer "not uploaded" even when the cleanup job had deleted the row. It now answers 404, which is what ticket 06 asks for.
4. Added `rawUploadMissing` to the existing `CRLF_INJECTION_LOGS` exclusion for `ConfirmImageService`. It logs only the Image ID and an outcome label.

Rejected: retrying the read, and holding the permit across the size check. Neither removes the window: something else can still delete the object.

## Code before
```java
// file: media/internal/service/ConfirmImageService.java
byte[] raw = storage.read(rawKey);   // NoSuchKeyException escapes -> 500

// file: media/internal/integration/S3ImageStorage.java
public byte[] read(String key) {
    return s3.getObjectAsBytes(request -> request.bucket(bucket).key(key)).asByteArray();
}
```

## Code after
```java
// file: media/internal/service/ConfirmImageService.java
Optional<byte[]> read = storage.read(rawKey);
if (read.isEmpty()) {
    // Deleted while this Confirm waited for a permit (error 0044).
    return rawUploadMissing(owner, imageId, started);
}
byte[] raw = read.get();

// file: media/internal/integration/S3ImageStorage.java
public Optional<byte[]> read(String key) {
    try {
        return Optional.of(s3.getObjectAsBytes(request -> request.bucket(bucket).key(key)).asByteArray());
    } catch (NoSuchKeyException e) {
        return Optional.empty();
    }
}
```

## Prevention / lessons
Treat every S3 read after a check as able to miss. Concurrency tests should force the losing interleaving with latches, not rely on timing.

## Verification
- `./mvnw -Dit.test=ConfirmRaceIT verify` failed before the fix (2 failures, 500s) and passes after it.
- All 52 media tests pass.
- Full `./mvnw spotless:apply` then `./mvnw verify`, run in a clean worktree off `HEAD` plus only this fix (the shared checkout had another session's unfinished files, see 0050): BUILD SUCCESS, 308 integration tests, 0 failures, including spotbugs and OpenAPI drift.
