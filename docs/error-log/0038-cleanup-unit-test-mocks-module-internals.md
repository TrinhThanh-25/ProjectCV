# 0038 — PendingImageCleanupServiceTest mocks media internals with Mockito

- **Date/time found:** 2026-12-01 19:10 (+07:00)
- **Date/time resolved:** —
- **Status:** open
- **Severity:** low
- **Module / feature:** media / discard unconfirmed Images
- **Related issue / spec:** `.scratch/media-upload/issues/07-discard-unconfirmed-images.md`
- **Related commits:**
  - Introduced by: `7a8570f` feat(media): discard unconfirmed Images after 24 hours
  - Fixed by: —
- **Related branch / PR:** feat/accounts-and-auth

## What occurred
The Standards review found that the unit test mocks `StaleImageBatches`, `ImageStorage` and the `DiscardedImage` projection. All three are internal to `media`.

Found by the `code-review` skill (media-upload, `d6ae9e1...HEAD`).

```text
PendingImageCleanupServiceTest.java:26  DiscardedImage image = mock(DiscardedImage.class);
PendingImageCleanupServiceTest.java:39  StaleImageBatches batches = mock(StaleImageBatches.class);
PendingImageCleanupServiceTest.java:42  ImageStorage storage = mock(ImageStorage.class);
```

## Evidence
- **Logs:** n/a (found in review)
- **Failing test or command:** n/a (found in review)
- **Stack trace:** n/a
- **Database state:** n/a
- **Request / response:** n/a
- **Screenshots / files:** n/a

docs/standards/testing.md:29: "Mockito is used only at module API boundaries."

## Root cause
The storage-failure path (error 0036) was covered with a quick mock-based unit test, not an integration test with a failing storage fake.

## Risks it brings
Low. The test couples to internal collaborators and can pass while the real wiring is broken. It also sets a precedent that conflicts with the standard.

## How we solved it
Not fixed. Proposed fix: cover the storage-failure path in `PendingImageCleanupIT` with a failing `ImageStorage` test double bean (or a MinIO object that can't be deleted), then delete the mock-based test only once the IT covers the same behaviour.

## Code before
```java
StaleImageBatches batches = mock(StaleImageBatches.class);
```

## Code after
```java
// proposed: IT with a failing ImageStorage test bean
```

## Prevention / lessons
Reviewers check for `mock(` on non-API types.

## Verification
Not yet verified: open.
