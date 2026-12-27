# 0040 — The cleanup-job-vs-Confirm race and Confirm's `gone` path have no test

- **Date/time found:** 2026-12-01 19:10 (+07:00)
- **Date/time resolved:** —
- **Status:** open
- **Severity:** low
- **Module / feature:** media / Confirm + cleanup job
- **Related issue / spec:** `.scratch/media-upload/issues/06-repeat-and-concurrent-confirm.md, 07-discard-unconfirmed-images.md`
- **Related commits:**
  - Introduced by: `079bb09` feat(media): repeat and concurrent Confirm, and the processing cap; `7a8570f` feat(media): discard unconfirmed Images after 24 hours
  - Fixed by: —
- **Related branch / PR:** feat/accounts-and-auth

## What occurred
Both review axes found that the contended path between the cleanup job and Confirm is untested. Ticket 06 requires: "If it's gone (the cleanup job won), the written sizes are deleted and the response is 404." No test drives `outcome=gone`, and `PendingImageCleanupIT` runs nothing in parallel.

Found by the `code-review` skill (media-upload, `d6ae9e1...HEAD`).

```text
ConfirmImageService.java:116-123  if (!records.markConfirmed(...) && !records.isConfirmed(imageId)) { ... outcome=gone ... 404 }  // no test reaches this
```

## Evidence
- **Logs:** n/a (found in review)
- **Failing test or command:** n/a (found in review)
- **Stack trace:** n/a
- **Database state:** n/a
- **Request / response:** n/a
- **Screenshots / files:** n/a

docs/standards/testing.md:38: "Contended write path: a concurrency test." `grep -rn gone src/test/.../media` finds no assertion on this path.

## Root cause
The tests for the guard covered each side alone: a sequential conditional delete, and two Confirms. They did not cover the cross-component interleaving.

## Risks it brings
Low/medium. A regression in the conditional flip or delete would leave orphaned public sizes, or confirm a deleted row, and no test would fail.

## How we solved it
Not fixed. Proposed fix: an IT that deletes the row (or runs the job with the clock advanced) between processing and `markConfirmed`, using a latch in a test `ImageStorage`. It should assert 404 `MEDIA_IMAGE_NOT_FOUND` and that no `images/<id>/*` objects remain.

## Code before
```java
(no test)
```

## Code after
```java
(proposed ConfirmCleanupRaceIT)
```

## Prevention / lessons
For every conditional write that guards a race, write a test where the other side wins.

## Verification
Not yet verified: open.
